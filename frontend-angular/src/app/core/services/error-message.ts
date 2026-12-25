import { HttpErrorResponse } from '@angular/common/http';
import { ProblemDetail } from '../models/api.models';

/** Converts an HTTP error (RFC 7807 problem detail or network failure) into a user-friendly message. */
export function toErrorMessage(error: unknown): string {
  if (error instanceof HttpErrorResponse) {
    if (error.status === 0) {
      return 'Cannot reach the API. Check that the backend is running and the API URL in Settings.';
    }
    const problem = (error.error ?? {}) as ProblemDetail;
    if (problem.errors && Object.keys(problem.errors).length) {
      return Object.entries(problem.errors).map(([field, msg]) => `${field}: ${msg}`).join('; ');
    }
    const base = problem.detail || problem.title || error.statusText || 'Request failed';
    return problem.correlationId ? `${base} (ref: ${problem.correlationId})` : base;
  }
  return error instanceof Error ? error.message : 'Unexpected error';
}
