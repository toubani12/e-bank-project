import { HttpErrorResponse } from '@angular/common/http';

export type Flash = { ok: boolean; text: string } | null;

export function errorText(e: HttpErrorResponse): string {
  if (e.error?.detail) return e.error.detail;
  if (e.status === 403) return 'Accès refusé';
  if (e.status >= 500 || e.status === 0) return 'Service momentanément indisponible';
  return `Erreur ${e.status}`;
}
