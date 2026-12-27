// Rejoue les scénarios de démonstration du sujet, à travers la gateway et le vrai bot (API Telegram simulée).
// Prérequis : tools/telegram-simulator lancé, .env pointant sur le simulateur, scripts/start.sh terminé.
// Lancement : node scripts/scenarios.mjs
import { execFileSync } from 'node:child_process';

const GATEWAY = 'http://localhost:9080';
const CREDIT = 'http://localhost:9083';
const KEYCLOAK = 'http://localhost:8190/realms/ebank-realm/protocol/openid-connect/token';
const SIM = 'http://localhost:9097';
const TELEGRAM_USER = 1001;

const sleep = (ms) => new Promise((r) => setTimeout(r, ms));
let failures = 0;
function check(label, ok, detail = '') {
  if (!ok) failures++;
  console.log(`${ok ? '  OK   ' : '  ECHEC'} ${label}${detail !== '' ? ' : ' + detail : ''}`);
}
const step = (title) => console.log(`\n${title}`);

async function login(username) {
  const res = await fetch(KEYCLOAK, {
    method: 'POST',
    body: new URLSearchParams({ grant_type: 'password', client_id: 'ebank-tests', username, password: '1234', scope: 'openid' }),
  });
  if (!res.ok) throw new Error(`Connexion ${username} impossible (${res.status})`);
  return (await res.json()).access_token;
}
async function api(token, method, path, body, base = GATEWAY) {
  const res = await fetch(base + path, {
    method,
    headers: { ...(token && { Authorization: `Bearer ${token}` }), 'Content-Type': 'application/json', Accept: 'application/json, text/event-stream' },
    body: body && JSON.stringify(body),
  });
  const text = await res.text();
  let data = null;
  try { data = JSON.parse(text); } catch { /* réponse vide ou non JSON */ }
  return { status: res.status, data };
}
async function waitFor(read, ok, timeout = 60000) {
  const end = Date.now() + timeout;
  let value;
  do {
    value = await read().catch(() => undefined);
    if (value !== undefined && ok(value)) return value;
    await sleep(500);
  } while (Date.now() < end);
  return value;
}

const history = async () => (await fetch(`${SIM}/sim/messages?user=${TELEGRAM_USER}`)).json();
async function exchange(path, body) {
  const before = (await history()).filter((m) => !m.me).length;
  await fetch(SIM + path, { method: 'POST', body: JSON.stringify({ user: TELEGRAM_USER, ...body }) });
  const list = await waitFor(async () => (await history()).filter((m) => !m.me), (l) => l.length > before, 30000);
  if (list.length <= before) throw new Error('Le bot ne répond pas');
  return list.at(-1);
}
const say = (text) => exchange('/sim/message', { text });
const click = (data) => exchange('/sim/click', { data });

const kafka = (args, input) => execFileSync('docker', ['compose', 'exec', '-T', 'kafka', ...args], { input, encoding: 'utf8', stdio: ['pipe', 'pipe', 'ignore'] });
function readTopic() {
  let out = '';
  try {
    out = kafka(['/opt/kafka/bin/kafka-console-consumer.sh', '--bootstrap-server', 'localhost:9092', '--topic', 'credit-events',
      '--from-beginning', '--timeout-ms', '6000', '--property', 'print.key=true', '--property', 'key.separator=|']);
  } catch (e) { out = e.stdout ?? ''; }
  return out.split('\n').filter((l) => l.includes('|{'));
}

const [client1, client2, advisor] = await Promise.all(['client1', 'client2', 'conseiller1'].map(login));
const mine = async (t = client1) => (await api(t, 'GET', '/credit-requests/mine')).data;
const stats = async () => (await api(advisor, 'GET', '/credit-requests/stats')).data;
const notifications = async (ref) => (await api(client1, 'GET', '/notifications')).data.filter((n) => n.reference === ref);

const statsBefore = await stats();
const countBefore = (await mine()).length;

step('1. Dépôt depuis Angular (même API que le formulaire)');
const angular = (await api(client1, 'POST', '/credit-requests', { amount: 80000, durationMonths: 36 })).data;
check('référence et statut En attente', /^CR-/.test(angular.reference) && angular.status === 'EN_ATTENTE', angular.reference);
const invalid = await api(client1, 'POST', '/credit-requests', { amount: 10, durationMonths: 36 });
check('montant hors limites refusé', invalid.status === 400, invalid.data?.detail);

step('2. Association du compte Telegram');
await api(client1, 'DELETE', '/telegram-link');
check('bot refusé sans association', (await say('/credit')).text.includes("n'est pas associé"));
const { code } = (await api(client1, 'POST', '/telegram-link/code')).data;
const linked = await say(`/start ${code}`);
check('code accepté', linked.text.includes('Hassan Elhoumi'), linked.text.split('\n')[0]);
check('code utilisable une seule fois', (await say(`/start ${code}`)).text.includes('invalide'));

step('3. Dépôt Telegram interrompu avant confirmation');
const count = (await mine()).length;
await say('/credit');
await say('30000');
const abandoned = await say('12');
check('récapitulatif avec boutons', abandoned.buttons?.length === 2);
await say('/annuler');
await click(abandoned.buttons[0].callback_data);
check('aucune demande créée', (await mine()).length === count);

step('4. Dépôt Telegram confirmé (outil MCP submitCreditRequest)');
await say('/credit');
await say('50 000 DH');
const recap = await say('24 mois');
check('rien en base avant la confirmation', (await mine()).length === count);
const done = await click(recap.buttons[0].callback_data);
const telegramRef = done.text.match(/CR-\S+/)?.[0];
check('référence renvoyée dans le chat', !!telegramRef, telegramRef);
await click(recap.buttons[0].callback_data);
const list = await mine();
check('un second clic ne crée pas de doublon', list.length === count + 1);
check('les deux demandes sont dans l\'espace client', [angular.reference, telegramRef].every((r) => list.some((x) => x.reference === r)));
check('canal TELEGRAM, même client', list.find((r) => r.reference === telegramRef)?.channel === 'TELEGRAM');

step('5. Droits appliqués côté serveur');
const forbidden = async (label, expected, ...args) => { const r = await api(...args); check(label, r.status === expected, r.status); };
await forbidden('sans jeton', 401, null, 'GET', '/credit-requests/mine');
await forbidden('client2 ne lit pas la demande de client1', 403, client2, 'GET', `/credit-requests/${telegramRef}`);
await forbidden('client1 lit sa demande', 200, client1, 'GET', `/credit-requests/${telegramRef}`);
await forbidden('client interdit de tableau de bord', 403, client1, 'GET', '/credit-requests/stats');
await forbidden('client interdit de décision', 403, client1, 'PUT', `/credit-requests/${telegramRef}/decision`, { accepted: true, reason: 'moi' });
await forbidden('client interdit de journal d\'audit', 403, client1, 'GET', `/audit/${telegramRef}`);
await forbidden('conseiller ne dépose pas de demande', 403, advisor, 'POST', '/credit-requests', { amount: 5000, durationMonths: 12 });
await forbidden('client n\'appelle pas les outils MCP', 403, client1, 'POST', '/mcp', { jsonrpc: '2.0', id: 1, method: 'tools/list' }, CREDIT);

step('6. Décision pendant l\'arrêt de notification-service');
const pending = (await api(advisor, 'GET', '/credit-requests')).data;
check('le conseiller voit les deux demandes', [angular.reference, telegramRef].every((r) => pending.some((x) => x.reference === r)));
execFileSync('scripts/stop.sh', ['notification-service']);
await forbidden('motif obligatoire', 400, advisor, 'PUT', `/credit-requests/${telegramRef}/decision`, { accepted: true, reason: ' ' });
await forbidden('demande Telegram acceptée', 200, advisor, 'PUT', `/credit-requests/${telegramRef}/decision`, { accepted: true, reason: 'Dossier solide' });
await forbidden('décision définitive', 409, advisor, 'PUT', `/credit-requests/${telegramRef}/decision`, { accepted: false, reason: 'Autre avis' });
const updated = (await mine()).find((r) => r.reference === telegramRef);
check('statut et motif dans l\'espace client', updated.status === 'ACCEPTEE' && updated.reason === 'Dossier solide');
const after = await stats();
check('tableau de bord mis à jour', after.accepted === statsBefore.accepted + 1 && after.pending === statsBefore.pending + 1, JSON.stringify(after));
const tomorrow = new Date(Date.now() + 86400000).toISOString();
const empty = (await api(advisor, 'GET', `/credit-requests/stats?from=${tomorrow}`)).data;
check('filtre de période', empty.pending + empty.accepted + empty.refused === 0);

step('7. Redémarrage du consommateur');
execFileSync('scripts/start.sh', ['notification-service'], { stdio: 'ignore' });
const received = await waitFor(() => notifications(telegramRef), (n) => n.length > 0, 120000);
check('notification reçue après redémarrage', received?.length === 1, received?.[0]?.message);

step('8. Rejeu du même événement Kafka');
const records = readTopic().filter((l) => l.startsWith(telegramRef + '|'));
check('dépôt et décision publiés avec la référence comme clé', records.length === 2);
const decided = records.find((l) => l.includes('CREDIT_REQUEST_DECIDED'));
kafka(['/opt/kafka/bin/kafka-console-producer.sh', '--bootstrap-server', 'localhost:9092', '--topic', 'credit-events',
  '--property', 'parse.key=true', '--property', 'key.separator=|'], decided + '\n');
await sleep(4000);
check('événement présent deux fois dans le topic', readTopic().filter((l) => l === decided).length === 2);
check('une seule notification', (await waitFor(() => notifications(telegramRef), (n) => n.length > 0))?.length === 1);

step('9. Extension : journal d\'audit');
const audit = await waitFor(async () => (await api(advisor, 'GET', `/audit/${telegramRef}`)).data, (a) => a?.length >= 2, 15000);
check('dépôt puis décision, sans doublon', audit.map((e) => e.type).join() === 'CREDIT_REQUEST_CREATED,CREDIT_REQUEST_DECIDED',
  audit.map((e) => `${e.actor} ${e.status}`).join(' > '));

step('10. Services existants');
check('comptes de client1', (await api(client1, 'GET', '/accounts/me')).data?.length === 2);
check('clients visibles par le conseiller', (await api(advisor, 'GET', '/customers')).data?.length === 2);
const accounts = (await api(advisor, 'GET', '/accounts')).data;
check('comptes enrichis via Feign', accounts?.[0]?.customer?.lastName === 'Elhoumi');

console.log(`\nDemandes de client1 : ${countBefore} avant, ${(await mine()).length} après`);
console.log(failures ? `${failures} vérification(s) en échec` : 'Tous les scénarios sont validés');
process.exit(failures ? 1 : 0);
