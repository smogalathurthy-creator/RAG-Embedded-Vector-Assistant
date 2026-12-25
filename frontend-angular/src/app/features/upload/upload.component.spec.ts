import { provideHttpClient } from '@angular/common/http';
import { provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { provideNoopAnimations } from '@angular/platform-browser/animations';
import { provideRouter } from '@angular/router';
import { UploadComponent } from './upload.component';

describe('UploadComponent', () => {
  beforeEach(() => TestBed.configureTestingModule({
    imports: [UploadComponent],
    providers: [provideHttpClient(), provideHttpClientTesting(), provideRouter([]), provideNoopAnimations()]
  }));

  it('validates file types and sizes on the client', () => {
    const component = TestBed.createComponent(UploadComponent).componentInstance;
    component.addFiles([
      new File(['hello'], 'policy.txt'),
      new File(['x'], 'malware.exe'),
      new File([], 'empty.pdf')
    ]);
    const states = (component as unknown as { items: () => { state: string }[] }).items().map((i) => i.state);
    expect(states).toEqual(['queued', 'error', 'error']);
    expect(component.hasQueued()).toBeTrue();
  });
});
