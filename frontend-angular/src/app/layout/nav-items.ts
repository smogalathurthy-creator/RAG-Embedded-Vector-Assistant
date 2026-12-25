/** Sidebar navigation definition. */
export interface NavItem {
  label: string;
  icon: string;
  route: string;
  adminOnly?: boolean;
}

export const NAV_ITEMS: NavItem[] = [
  { label: 'Dashboard', icon: 'dashboard', route: '/dashboard' },
  { label: 'Documents', icon: 'folder', route: '/documents' },
  { label: 'Upload', icon: 'cloud_upload', route: '/upload', adminOnly: true },
  { label: 'Search', icon: 'manage_search', route: '/search' },
  { label: 'Chat Assistant', icon: 'forum', route: '/chat' },
  { label: 'Evaluation', icon: 'fact_check', route: '/evaluation' },
  { label: 'Monitoring', icon: 'monitoring', route: '/monitoring' },
  { label: 'Settings', icon: 'settings', route: '/settings' }
];
