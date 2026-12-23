import { signal } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { provideTransloco } from '@jsverse/transloco';
import { of, throwError } from 'rxjs';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { People } from '../../core/people';
import { ResidencyApi } from '../../core/residency';
import ResidentsPage from './residents.page';

const member = (userId: number, type = 'OWNER') => ({ userId, type, since: '2026-12-01T00:00:00Z' });
const flat = (id: number, label: string, members: ReturnType<typeof member>[]) => ({ id, towerId: 4, towerCode: 'B2', floor: 5, number: 503, label, members });

describe('residents page', () => {
  const residency = { towers: vi.fn(), flatsInTower: vi.fn(), removeMember: vi.fn() };
  const people = { names: signal({ 10: 'Asha Patil', 11: 'Rohan Patil' }), committee: signal({}), ensure: vi.fn() };

  function render() {
    TestBed.configureTestingModule({
      providers: [
        provideRouter([]),
        provideTransloco({ config: { availableLangs: ['en'], defaultLang: 'en' }, loader: class { getTranslation() { return of({}); } } }),
        { provide: ResidencyApi, useValue: residency },
        { provide: People, useValue: people },
      ],
    });
    const f = TestBed.createComponent(ResidentsPage);
    f.detectChanges();
    return f;
  }
  const text = (f: ReturnType<typeof render>) => (f.nativeElement as HTMLElement).textContent!;
  const click = (f: ReturnType<typeof render>, label: string) => {
    [...(f.nativeElement as HTMLElement).querySelectorAll('button')].filter((b) => b.textContent!.includes(label)).at(-1)!.click();
    f.detectChanges();
  };

  beforeEach(() => {
    vi.clearAllMocks();
    residency.towers.mockReturnValue(of([{ id: 4, code: 'B2', name: 'Bloom', residentialFloors: 30 }]));
    residency.flatsInTower.mockReturnValue(of([flat(1, 'B2-503', [member(10), member(11, 'TENANT')]), flat(2, 'B2-504', [])]));
  });

  it('shows names for the flats someone registered from', () => {
    const f = render();
    expect(text(f)).toContain('B2-503');
    expect(text(f)).toContain('Asha Patil');
    expect(text(f)).not.toContain('B2-504');
    expect(people.ensure).toHaveBeenCalledWith([10, 11]);
  });

  it('marks a flat that has more than two', () => {
    residency.flatsInTower.mockReturnValue(of([flat(1, 'B2-503', [member(10), member(11), member(12)])]));
    expect(text(render())).toContain('residents.over');
  });

  it('removes only after confirming, and says when it failed', () => {
    residency.removeMember.mockReturnValueOnce(throwError(() => new Error())).mockReturnValue(of(flat(1, 'B2-503', [member(10)])));
    const f = render();
    const trash = [...(f.nativeElement as HTMLElement).querySelectorAll<HTMLButtonElement>('.trash')].at(-1)!;
    trash.click();
    f.detectChanges();
    expect(trash.getAttribute('aria-expanded')).toBe('true');
    expect(residency.removeMember).not.toHaveBeenCalled();
    click(f, 'residents.remove');
    expect(text(f)).toContain('act.failed');
    click(f, 'residents.remove');
    expect(residency.removeMember).toHaveBeenCalledWith(1, 11);
    expect(text(f)).not.toContain('Rohan Patil');
  });
});
