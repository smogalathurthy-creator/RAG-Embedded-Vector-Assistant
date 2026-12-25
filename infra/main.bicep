// =====================================================================================
// RAG Embedded Vector Assistant - Azure infrastructure
//   * Log Analytics + Application Insights (workspace-based)
//   * Key Vault (RBAC) holding GitHub Copilot token, MongoDB URI, JWT secret, admin password
//   * Linux App Service plan + Web App for Containers (backend) with a "staging" slot
//     for zero-downtime blue/green deployment and instant rollback (slot swap)
//   * Azure Static Web App (Angular frontend)
// Deploy: az deployment group create -g <rg> -f infra/main.bicep -p infra/main.parameters.json \
//           -p copilotGithubToken=... mongodbUri=... jwtSecret=... adminPassword=...
// =====================================================================================

targetScope = 'resourceGroup'

@description('Short prefix used for all resource names (3-12 lowercase chars).')
@minLength(3)
@maxLength(12)
param namePrefix string = 'ragassist'

@description('Deployment environment tag.')
@allowed(['dev', 'test', 'prod'])
param environmentName string = 'prod'

@description('Azure region for compute and data resources.')
param location string = resourceGroup().location

@description('Region for the Static Web App (limited set of regions).')
@allowed(['westus2', 'centralus', 'eastus2', 'westeurope', 'eastasia'])
param staticWebAppLocation string = 'eastus2'

@description('App Service plan SKU. P0v3+ supports deployment slots.')
param appServiceSku string = 'P0v3'

@description('Fully-qualified backend container image, e.g. ghcr.io/org/rag-embedded-vector-backend:latest')
param backendImage string

@description('Container registry server URL.')
param registryServer string = 'https://ghcr.io'

@description('Registry username (leave empty for public images).')
param registryUsername string = ''

@secure()
@description('Registry password / PAT with read:packages (leave empty for public images).')
param registryPassword string = ''

@secure()
@description('GitHub token for Copilot chat (fine-grained PAT with the "Copilot Requests" permission).')
param copilotGithubToken string

@description('Copilot model id (empty = account default), e.g. claude-sonnet-5.5.')
param copilotModel string = ''

@secure()
@description('MongoDB Atlas connection string (mongodb+srv://...).')
param mongodbUri string

@secure()
@description('JWT HMAC secret (>= 32 bytes). Generate with: openssl rand -base64 48')
param jwtSecret string

@secure()
@description('Initial admin password.')
param adminPassword string

@secure()
@description('Initial analyst (read-only) password.')
param userPassword string = ''

@description('Additional allowed CORS origins (the Static Web App hostname is added automatically).')
param extraCorsOrigins array = []

var suffix = uniqueString(resourceGroup().id, namePrefix)
var tags = {
  application: 'rag-embedded-vector-assistant'
  environment: environmentName
  managedBy: 'bicep'
}
var keyVaultSecretsUserRoleId = '4633458b-17de-408a-b874-0445c86b69e6'

// ---------------- Observability ----------------
resource logAnalytics 'Microsoft.OperationalInsights/workspaces@2023-09-01' = {
  name: '${namePrefix}-log-${suffix}'
  location: location
  tags: tags
  properties: {
    sku: { name: 'PerGB2018' }
    retentionInDays: 30
  }
}

resource appInsights 'Microsoft.Insights/components@2020-02-02' = {
  name: '${namePrefix}-ai-${suffix}'
  location: location
  kind: 'web'
  tags: tags
  properties: {
    Application_Type: 'web'
    WorkspaceResourceId: logAnalytics.id
    IngestionMode: 'LogAnalytics'
  }
}

// ---------------- Secrets ----------------
resource keyVault 'Microsoft.KeyVault/vaults@2023-07-01' = {
  name: take('${namePrefix}kv${suffix}', 24)
  location: location
  tags: tags
  properties: {
    tenantId: subscription().tenantId
    sku: { family: 'A', name: 'standard' }
    enableRbacAuthorization: true
    enableSoftDelete: true
    softDeleteRetentionInDays: 30
    enablePurgeProtection: true
    publicNetworkAccess: 'Enabled'
  }
}

var secretValues = {
  'copilot-github-token': copilotGithubToken
  'mongodb-uri': mongodbUri
  'jwt-secret': jwtSecret
  'admin-password': adminPassword
  'user-password': empty(userPassword) ? 'unset-${uniqueString(suffix, 'user')}' : userPassword
}

resource secrets 'Microsoft.KeyVault/vaults/secrets@2023-07-01' = [for s in items(secretValues): {
  parent: keyVault
  name: s.key
  properties: { value: s.value }
}]

func kvRef(vaultName string, secretName string) string =>
  '@Microsoft.KeyVault(VaultName=${vaultName};SecretName=${secretName})'

// ---------------- Frontend ----------------
resource staticWebApp 'Microsoft.Web/staticSites@2023-12-01' = {
  name: '${namePrefix}-swa-${suffix}'
  location: staticWebAppLocation
  tags: tags
  sku: { name: 'Standard', tier: 'Standard' }
  properties: {
    stagingEnvironmentPolicy: 'Enabled'
    allowConfigFileUpdates: true
  }
}

// ---------------- Backend ----------------
resource plan 'Microsoft.Web/serverfarms@2023-12-01' = {
  name: '${namePrefix}-plan-${suffix}'
  location: location
  tags: tags
  kind: 'linux'
  sku: { name: appServiceSku }
  properties: { reserved: true }
}

var corsOrigins = union(['https://${staticWebApp.properties.defaultHostname}'], extraCorsOrigins)

var appSettings = [
  { name: 'WEBSITES_PORT', value: '8080' }
  { name: 'WEBSITES_ENABLE_APP_SERVICE_STORAGE', value: 'true' }
  { name: 'SPRING_PROFILES_ACTIVE', value: 'prod' }
  { name: 'RAG_STORAGE_PATH', value: '/home/data/uploads' }
  { name: 'APPLICATIONINSIGHTS_CONNECTION_STRING', value: appInsights.properties.ConnectionString }
  { name: 'APPLICATIONINSIGHTS_ROLE_NAME', value: 'rag-backend' }
  { name: 'COPILOT_GITHUB_TOKEN', value: kvRef(keyVault.name, 'copilot-github-token') }
  { name: 'COPILOT_MODEL', value: copilotModel }
  { name: 'COPILOT_BASE_DIRECTORY', value: '/home/data/copilot' }
  { name: 'MONGODB_URI', value: kvRef(keyVault.name, 'mongodb-uri') }
  { name: 'MONGODB_DATABASE', value: 'rag_knowledge' }
  { name: 'ATLAS_CREATE_INDEXES', value: 'true' }
  { name: 'JWT_SECRET', value: kvRef(keyVault.name, 'jwt-secret') }
  { name: 'JWT_ISSUER', value: 'rag-embedded-vector-assistant' }
  { name: 'APP_ADMIN_PASSWORD', value: kvRef(keyVault.name, 'admin-password') }
  { name: 'APP_USER_PASSWORD', value: kvRef(keyVault.name, 'user-password') }
  { name: 'CORS_ALLOWED_ORIGINS', value: join(corsOrigins, ',') }
  { name: 'SWAGGER_ENABLED', value: environmentName == 'prod' ? 'false' : 'true' }
  { name: 'DOCKER_REGISTRY_SERVER_URL', value: registryServer }
  { name: 'DOCKER_REGISTRY_SERVER_USERNAME', value: registryUsername }
  { name: 'DOCKER_REGISTRY_SERVER_PASSWORD', value: registryPassword }
]

var siteConfig = {
  linuxFxVersion: 'DOCKER|${backendImage}'
  alwaysOn: true
  http20Enabled: true
  minTlsVersion: '1.2'
  ftpsState: 'Disabled'
  healthCheckPath: '/actuator/health/readiness'
  appSettings: appSettings
}

resource backend 'Microsoft.Web/sites@2023-12-01' = {
  name: '${namePrefix}-api-${suffix}'
  location: location
  tags: tags
  kind: 'app,linux,container'
  identity: { type: 'SystemAssigned' }
  properties: {
    serverFarmId: plan.id
    httpsOnly: true
    clientAffinityEnabled: false
    siteConfig: siteConfig
  }
}

resource stagingSlot 'Microsoft.Web/sites/slots@2023-12-01' = {
  parent: backend
  name: 'staging'
  location: location
  tags: tags
  kind: 'app,linux,container'
  identity: { type: 'SystemAssigned' }
  properties: {
    serverFarmId: plan.id
    httpsOnly: true
    siteConfig: siteConfig
  }
}

resource backendKvAccess 'Microsoft.Authorization/roleAssignments@2022-04-01' = {
  name: guid(keyVault.id, backend.id, keyVaultSecretsUserRoleId)
  scope: keyVault
  properties: {
    principalId: backend.identity.principalId
    principalType: 'ServicePrincipal'
    roleDefinitionId: subscriptionResourceId('Microsoft.Authorization/roleDefinitions', keyVaultSecretsUserRoleId)
  }
}

resource slotKvAccess 'Microsoft.Authorization/roleAssignments@2022-04-01' = {
  name: guid(keyVault.id, stagingSlot.id, keyVaultSecretsUserRoleId)
  scope: keyVault
  properties: {
    principalId: stagingSlot.identity.principalId
    principalType: 'ServicePrincipal'
    roleDefinitionId: subscriptionResourceId('Microsoft.Authorization/roleDefinitions', keyVaultSecretsUserRoleId)
  }
}

resource diagnostics 'Microsoft.Insights/diagnosticSettings@2021-05-01-preview' = {
  name: 'send-to-log-analytics'
  scope: backend
  properties: {
    workspaceId: logAnalytics.id
    logs: [
      { category: 'AppServiceHTTPLogs', enabled: true }
      { category: 'AppServiceConsoleLogs', enabled: true }
      { category: 'AppServiceAppLogs', enabled: true }
    ]
    metrics: [{ category: 'AllMetrics', enabled: true }]
  }
}

output backendUrl string = 'https://${backend.properties.defaultHostName}'
output backendAppName string = backend.name
output staticWebAppUrl string = 'https://${staticWebApp.properties.defaultHostname}'
output staticWebAppName string = staticWebApp.name
output appInsightsName string = appInsights.name
output keyVaultName string = keyVault.name
