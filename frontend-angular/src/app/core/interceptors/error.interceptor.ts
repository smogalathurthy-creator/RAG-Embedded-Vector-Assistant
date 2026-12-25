import { HttpErrorResponse, HttpInterceptorFn } from '@angular/common/http';
import { inject } from '@angular/core';
import { catchError, throwError } from 'rxjs';
import { AuthService } from '../services/auth.service';
import { NotificationService } from '../services/notification.service';
import { toErrorMessage } from '../services/error-message';

/** Global HTTP error handling: logs out on 401 and surfaces problem details as snackbars. */
export const errorInterceptor: HttpInterceptorFn = (req, next) => {
  const auth = inject(AuthService);
  const notify = inject(NotificationService);
  return next(req).pipe(
    catchError((error: unknown) => {
      if (error instanceof HttpErrorResponse) {
        const isLogin = req.url.endsWith('/api/auth/login');
        if (error.status === 401 && !isLogin) {
          notify.info('Your session has expired. Please sign in again.');
          auth.logout();
        } else if (error.status === 403) {
          notify.error('You do not have permission to perform this action.');
        } else {
          notify.error(toErrorMessage(error));
        }
      }
      return throwError(() => error);
    })
  );
};
