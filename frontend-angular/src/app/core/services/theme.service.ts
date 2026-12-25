import { Injectable, signal } from '@angular/core';

const THEME_KEY = 'rag.theme';

/** Light/dark theme toggle backed by the Material 3 `color-scheme` tokens. */
@Injectable({ providedIn: 'root' })
export class ThemeService {
  readonly dark = signal<boolean>(localStorage.getItem(THEME_KEY) === 'dark');

  constructor() {
    this.apply(this.dark());
  }

  toggle(): void {
    this.setDark(!this.dark());
  }

  setDark(dark: boolean): void {
    this.dark.set(dark);
    localStorage.setItem(THEME_KEY, dark ? 'dark' : 'light');
    this.apply(dark);
  }

  private apply(dark: boolean): void {
    document.documentElement.classList.toggle('dark-theme', dark);
  }
}
