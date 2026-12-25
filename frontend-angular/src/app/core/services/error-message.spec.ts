import { HttpErrorResponse } from '@angular/common/http';
import { toErrorMessage } from './error-message';

describe('toErrorMessage', () => {
  it('uses problem detail and correlation id', () => {
    const err = new HttpErrorResponse({ status: 409, error: { detail: 'Duplicate', correlationId: 'abc' } });
    expect(toErrorMessage(err)).toBe('Duplicate (ref: abc)');
  });

  it('formats validation errors', () => {
    const err = new HttpErrorResponse({ status: 400, error: { errors: { question: 'must not be blank' } } });
    expect(toErrorMessage(err)).toBe('question: must not be blank');
  });

  it('explains network failures', () => {
    expect(toErrorMessage(new HttpErrorResponse({ status: 0 }))).toContain('Cannot reach the API');
  });
});
