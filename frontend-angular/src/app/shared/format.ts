/** Shared formatting helpers. */
export function formatBytes(bytes: number): string {
  if (!bytes) {
    return '0 B';
  }
  const units = ['B', 'KB', 'MB', 'GB'];
  const i = Math.min(Math.floor(Math.log(bytes) / Math.log(1024)), units.length - 1);
  return `${(bytes / Math.pow(1024, i)).toFixed(i === 0 ? 0 : 1)} ${units[i]}`;
}

export function formatNumber(value: number | null | undefined): string {
  return new Intl.NumberFormat('en-US', { maximumFractionDigits: 1 }).format(value ?? 0);
}

export function percent(value: number | null | undefined): string {
  return `${Math.round((value ?? 0) * 100)}%`;
}
