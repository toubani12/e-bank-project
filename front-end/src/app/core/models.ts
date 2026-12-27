export type CreditStatus = 'EN_ATTENTE' | 'ACCEPTEE' | 'REFUSEE';
export type Channel = 'ANGULAR' | 'TELEGRAM';

export interface CreditRequest {
  reference: string; clientUsername: string; clientName: string; channel: Channel;
  amount: number; durationMonths: number; status: CreditStatus; createdAt: string;
  decidedAt: string | null; reason: string | null; decidedBy: string | null;
}
export interface CreditStats { pending: number; accepted: number; refused: number; averageDecisionSeconds: number | null; }
export interface Notification { eventId: string; reference: string; message: string; createdAt: string; }
export interface AuditEntry {
  eventId: string; type: 'CREDIT_REQUEST_CREATED' | 'CREDIT_REQUEST_DECIDED'; channel: Channel; actor: string;
  amount: number; durationMonths: number; status: CreditStatus; reason: string | null; occurredAt: string;
}
export interface BankAccount { accountId: string; balance: number; currency: string; type: 'CURRENT_ACCOUNT' | 'SAVING_ACCOUNT'; }
export interface LinkStatus { linked: boolean; linkedAt: string | null; }
export interface LinkCode { code: string; expiresAt: string; botUsername: string; }
export interface StartedSignup { signupId: string; telegramUrl: string; expiresAt: string; }

export const STATUS_LABEL: Record<CreditStatus, string> = { EN_ATTENTE: 'En attente', ACCEPTEE: 'Acceptée', REFUSEE: 'Refusée' };
export const CHANNEL_LABEL: Record<Channel, string> = { ANGULAR: 'Angular', TELEGRAM: 'Telegram' };
