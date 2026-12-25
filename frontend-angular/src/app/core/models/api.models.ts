/** TypeScript contracts mirroring the Spring Boot DTOs (see /v3/api-docs). */

export type DocumentStatus = 'PROCESSING' | 'READY' | 'FAILED';
export type SearchMode = 'VECTOR' | 'KEYWORD' | 'HYBRID';

export interface DocumentResponse {
  id: string;
  documentName: string;
  uploadDate: string;
  uploadedBy: string;
  contentType: string;
  sizeBytes: number;
  status: DocumentStatus;
  chunkCount: number;
  pageCount: number;
  errorMessage?: string | null;
}

export interface SearchRequest {
  query: string;
  topK?: number;
  mode?: SearchMode;
  documentIds?: string[];
}

export interface RetrievedChunk {
  chunkId: string;
  documentId: string;
  sourceDocument: string;
  pageNumber: number;
  chunkText: string;
  vectorScore: number;
  keywordScore: number;
  score: number;
}

export interface SearchResponse {
  retrievedChunks: RetrievedChunk[];
  scores: number[];
  mode: SearchMode;
  latencyMs: number;
}

export interface ChatRequest {
  sessionId: string;
  question: string;
}

export interface Citation {
  document: string;
  page: number;
  documentId?: string;
  chunkId?: string;
  snippet?: string;
  score?: number;
}

export interface TokenUsage {
  inputTokens: number;
  outputTokens: number;
  totalTokens: number;
}

export interface ChatResponse {
  answer: string;
  citations: Citation[];
  sessionId: string;
  responseTimeMs: number;
  tokenUsage: TokenUsage;
  answeredFromContext: boolean;
}

export interface ChatHistoryItem {
  id: string;
  sessionId: string;
  question: string;
  answer: string;
  citations: Citation[];
  timestamp: string;
  responseTimeMs: number;
}

export interface ChatSession {
  sessionId: string;
  title: string;
  turns: number;
  lastActivity: string;
}

export interface EvaluationCase {
  id?: string;
  question: string;
  expectedAnswer: string;
  expectedSources?: string[];
}

export interface EvaluationRunRequest {
  cases?: EvaluationCase[];
  useLlmJudge?: boolean;
}

export interface EvaluationResult {
  id: string;
  runId: string;
  testQuestion: string;
  expectedAnswer: string;
  generatedAnswer: string;
  faithfulnessScore: number;
  relevanceScore: number;
  contextPrecision: number;
  contextRecall: number;
  retrievedSources: string[];
  latencyMs: number;
  judge: string;
  timestamp: string;
}

export interface EvaluationSummary {
  runId: string;
  totalCases: number;
  avgFaithfulness: number;
  avgRelevance: number;
  avgContextPrecision: number;
  avgContextRecall: number;
  overallScore: number;
  avgLatencyMs: number;
  completedAt: string;
  results: EvaluationResult[];
}

export interface UsageTrendPoint {
  date: string;
  questions: number;
  embeddingRequests: number;
  chatTokens: number;
  embeddingTokens: number;
  avgResponseTimeMs: number;
}

export interface MetricsResponse {
  questionCount: number;
  uploadedDocuments: number;
  totalChunks: number;
  avgResponseTimeMs: number;
  tokenUsage: TokenUsage;
  embeddingRequests: number;
  chatCompletions: number;
  evaluationResults: number;
  trends: UsageTrendPoint[];
}

export interface LoginRequest {
  username: string;
  password: string;
}

export interface LoginResponse {
  accessToken: string;
  tokenType: string;
  expiresIn: number;
  username: string;
  roles: string[];
}

/** RFC 7807 problem detail returned by the backend GlobalExceptionHandler. */
export interface ProblemDetail {
  title?: string;
  detail?: string;
  status?: number;
  correlationId?: string;
  errors?: Record<string, string>;
}
