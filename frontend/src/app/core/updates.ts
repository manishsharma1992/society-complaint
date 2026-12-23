import { inject } from '@angular/core';
import { NavigationEnd, Router } from '@angular/router';

/** The built files of a release carry a hash in their name, so a name this page did not load means a newer release. */
const isNewer = (html: string) =>
  [...html.matchAll(/(?:main|styles)-[\w-]{8}\.(?:js|css)/g)].some(([file]) => !document.querySelector(`[src="${file}"], [href="${file}"]`));

/**
 * An app opened from the home screen stays in memory for days and would keep showing an old release. So whenever
 * someone comes back to it, look for a newer one and reload: at once if they have touched nothing on this screen,
 * otherwise when they go to another screen, so nothing typed, picked or half done is lost.
 */
export function reloadWhenUpdated(reload = () => location.reload()): void {
  let touched = false;
  let newer = false;
  for (const event of ['click', 'input', 'change']) {
    document.addEventListener(event, () => (touched = true), { capture: true });
  }
  inject(Router).events.subscribe((event) => {
    if (!(event instanceof NavigationEnd)) return;
    touched = false;
    if (newer) reload();
  });
  document.addEventListener('visibilitychange', async () => {
    if (document.visibilityState !== 'visible' || newer) return;
    try {
      const response = await fetch('/index.html', { cache: 'no-store' });
      newer = response.ok && isNewer(await response.text());
    } catch {
      return; // offline: the next return asks again
    }
    if (newer && !touched) reload();
  });
}
