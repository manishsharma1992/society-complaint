import { TestBed } from '@angular/core/testing';
import { NavigationEnd, Router } from '@angular/router';
import { Subject } from 'rxjs';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { reloadWhenUpdated } from './updates';

describe('reload when updated', () => {
  // new ones for each test: the listeners of the test before stay on the document
  let events: Subject<unknown>;
  let reload: ReturnType<typeof vi.fn<() => void>>;
  const release = (hash: string, ok = true) =>
    vi.stubGlobal('fetch', vi.fn().mockResolvedValue({ ok, text: () => Promise.resolve(`<script src="main-${hash}.js" type="module"></script>`) }));
  const comeBack = async () => {
    document.dispatchEvent(new Event('visibilitychange'));
    await new Promise((done) => setTimeout(done));
  };
  let running: HTMLScriptElement;

  beforeEach(() => {
    events = new Subject();
    reload = vi.fn<() => void>();
    running = document.createElement('script');
    running.type = 'text/plain';
    running.setAttribute('src', 'main-AAAAAAAA.js');
    document.head.append(running);
    TestBed.configureTestingModule({ providers: [{ provide: Router, useValue: { events } }] });
    TestBed.runInInjectionContext(() => reloadWhenUpdated(reload));
  });

  afterEach(() => {
    running.remove();
    vi.unstubAllGlobals();
  });

  it('reloads only for another release', async () => {
    release('AAAAAAAA');
    await comeBack();
    release('BBBBBBBB', false);
    await comeBack();
    vi.stubGlobal('fetch', vi.fn().mockRejectedValue(new Error('offline')));
    await comeBack();
    expect(reload).not.toHaveBeenCalled();

    release('BBBBBBBB');
    await comeBack();
    expect(reload).toHaveBeenCalled();
  });

  it('waits for the next screen when something was typed', async () => {
    release('BBBBBBBB');
    document.body.dispatchEvent(new Event('input'));
    await comeBack();
    expect(reload).not.toHaveBeenCalled();

    events.next(new NavigationEnd(1, '/profile', '/profile'));
    expect(reload).toHaveBeenCalledOnce();
  });
});
