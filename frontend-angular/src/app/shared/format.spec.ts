import { formatBytes, percent } from './format';

describe('format helpers', () => {
  it('formats bytes', () => {
    expect(formatBytes(0)).toBe('0 B');
    expect(formatBytes(1536)).toBe('1.5 KB');
  });

  it('formats percentages', () => {
    expect(percent(0.876)).toBe('88%');
    expect(percent(undefined)).toBe('0%');
  });
});
