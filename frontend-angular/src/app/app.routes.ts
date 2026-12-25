import { Routes } from '@angular/router';
import { adminGuard, authGuard } from './core/guards/auth.guard';
import { ShellComponent } from './layout/shell.component';

export const routes: Routes = [
  {
    path: 'login',
    title: 'Sign in',
    loadComponent: () => import('./features/login/login.component').then((m) => m.LoginComponent)
  },
  {
    path: '',
    component: ShellComponent,
    canActivate: [authGuard],
    children: [
      { path: '', pathMatch: 'full', redirectTo: 'dashboard' },
      {
        path: 'dashboard',
        title: 'Dashboard',
        loadComponent: () => import('./features/dashboard/dashboard.component').then((m) => m.DashboardComponent)
      },
      {
        path: 'documents',
        title: 'Document Library',
        loadComponent: () => import('./features/documents/documents.component').then((m) => m.DocumentsComponent)
      },
      {
        path: 'upload',
        title: 'Upload Documents',
        canActivate: [adminGuard],
        loadComponent: () => import('./features/upload/upload.component').then((m) => m.UploadComponent)
      },
      {
        path: 'search',
        title: 'Search',
        loadComponent: () => import('./features/search/search.component').then((m) => m.SearchComponent)
      },
      {
        path: 'chat',
        title: 'Chat Assistant',
        loadComponent: () => import('./features/chat/chat.component').then((m) => m.ChatComponent)
      },
      {
        path: 'evaluation',
        title: 'Evaluation',
        loadComponent: () => import('./features/evaluation/evaluation.component').then((m) => m.EvaluationComponent)
      },
      {
        path: 'monitoring',
        title: 'Monitoring',
        loadComponent: () => import('./features/monitoring/monitoring.component').then((m) => m.MonitoringComponent)
      },
      {
        path: 'settings',
        title: 'Settings',
        loadComponent: () => import('./features/settings/settings.component').then((m) => m.SettingsComponent)
      }
    ]
  },
  { path: '**', redirectTo: '' }
];
