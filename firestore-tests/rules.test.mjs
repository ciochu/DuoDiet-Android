import { readFileSync } from 'node:fs';
import { initializeTestEnvironment, assertSucceeds, assertFails } from '@firebase/rules-unit-testing';
import { doc, getDoc, setDoc, updateDoc, deleteDoc, collection, getDocs, serverTimestamp } from 'firebase/firestore';

const rules = readFileSync(process.argv[2], 'utf8');
const env = await initializeTestEnvironment({
  projectId: 'duodiet-rules-test',
  firestore: { rules, host: '127.0.0.1', port: 8080 },
});

const HH = 'hh_test';
const ADMIN = { uid: 'u_admin', email: 'przemyslawcioch@gmail.com' };
const PARTNER = { uid: 'u_partner', email: 'dot.piatka@gmail.com' };
const STRANGER = { uid: 'u_stranger', email: 'obcy@example.com' };

const recipeBase = (extra = {}) => ({
  id: 'r1', householdId: HH, title: 'Bób z tofu', ingredients: [{ name: 'Bób', amount: 200 }],
  authorId: ADMIN.uid, authorName: 'Przemek', authorEmail: ADMIN.email,
  isFavorite: false, ratings: {}, averageRating: 0, ratingsCount: 0, ...extra,
});

await env.withSecurityRulesDisabled(async (ctx) => {
  const db = ctx.firestore();
  await setDoc(doc(db, 'households', HH), {
    id: HH, name: 'Plan Rodzinny', ownerId: ADMIN.uid, memberIds: [ADMIN.uid, PARTNER.uid],
    inviteCode: 'DUO-1234', adminEmails: [ADMIN.email], premiumEmails: [ADMIN.email, PARTNER.email], planTier: 'premium',
  });
  await setDoc(doc(db, 'households', HH, 'recipes', 'r1'), recipeBase());
  await setDoc(doc(db, 'households', HH, 'recipes', 'r2'), recipeBase({ id: 'r2', authorId: PARTNER.uid, authorName: 'Dorota', authorEmail: PARTNER.email }));
  await setDoc(doc(db, 'households', HH, 'recipes', 'legacy'), { id: 'legacy', householdId: HH, title: 'Stary przepis', ingredients: [] });
});

const as = (u) => env.authenticatedContext(u.uid, { email: u.email }).firestore();
const admin = as(ADMIN), partner = as(PARTNER), stranger = as(STRANGER);
const r = (db, id) => doc(db, 'households', HH, 'recipes', id);

let passed = 0, failed = 0;
async function t(name, fn) {
  try { await fn(); passed++; console.log('  ✔', name); }
  catch (e) { failed++; console.log('  ✘', name, '\n     ', e.message?.split('\n')[0]); }
}

console.log('Odczyt');
await t('domownik czyta przepisy', () => assertSucceeds(getDocs(collection(partner, 'households', HH, 'recipes'))));
await t('obcy NIE czyta przepisów', () => assertFails(getDocs(collection(stranger, 'households', HH, 'recipes'))));

console.log('Edycja przepisów');
await t('autor (Dorota) edytuje swój przepis', () => assertSucceeds(updateDoc(r(partner, 'r2'), { title: 'Mój nowy tytuł' })));
await t('Dorota NIE edytuje przepisu admina', () => assertFails(updateDoc(r(partner, 'r1'), { title: 'Zmiana' })));
await t('Dorota NIE edytuje przepisu bez autora', () => assertFails(updateDoc(r(partner, 'legacy'), { title: 'Zmiana' })));
await t('autor NIE przepisuje autorstwa na kogoś innego', () => assertFails(updateDoc(r(partner, 'r2'), { authorId: STRANGER.uid })));
await t('admin edytuje przepis Doroty', () => assertSucceeds(updateDoc(r(admin, 'r2'), { title: 'Poprawione przez admina' })));
await t('admin uzupełnia autora starego przepisu', () => assertSucceeds(updateDoc(r(admin, 'legacy'), { authorId: ADMIN.uid, authorName: 'Przemek', authorEmail: ADMIN.email })));
await t('Android: admin zapis z merge', () => assertSucceeds(setDoc(r(admin, 'r1'), { id: 'r1', householdId: HH, title: 'Bób z tofu v2', ingredients: [], authorId: ADMIN.uid }, { merge: true })));
await t('Dorota tworzy przepis jako autor', () => assertSucceeds(setDoc(r(partner, 'r3'), recipeBase({ id: 'r3', authorId: PARTNER.uid }))));
await t('Dorota NIE tworzy przepisu podszywając się pod admina', () => assertFails(setDoc(r(partner, 'r4'), recipeBase({ id: 'r4', authorId: ADMIN.uid }))));
await t('Dorota NIE usuwa przepisu admina', () => assertFails(deleteDoc(r(partner, 'r1'))));

console.log('Wspólne pola (ulubione / statystyki WEB)');
await t('Dorota dodaje przepis admina do ulubionych', () => assertSucceeds(updateDoc(r(partner, 'r1'), { isFavorite: true })));
await t('WEB: pełny setDoc z isFavorite+likesCount+updatedAt', async () => {
  const snap = await getDoc(r(partner, 'r1'));
  await assertSucceeds(setDoc(r(partner, 'r1'), { ...snap.data(), isFavorite: false, likesCount: 3, updatedAt: serverTimestamp() }));
});
await t('WEB: statystyki zjedzenia', () => assertSucceeds(updateDoc(r(partner, 'r1'), { eatenCountTotal: 1, globalEatenCount: 26, eatenCountPerProfile: { p1: 1 }, updatedAt: serverTimestamp() })));

console.log('Oceny (jeden głos)');
await t('Dorota ocenia przepis admina pierwszy raz', () => assertSucceeds(updateDoc(r(partner, 'r1'), { [`ratings.${PARTNER.uid}`]: 8, averageRating: 8, ratingsCount: 1 })));
await t('Dorota NIE zmienia już oddanej oceny', () => assertFails(updateDoc(r(partner, 'r1'), { [`ratings.${PARTNER.uid}`]: 10, averageRating: 10, ratingsCount: 1 })));
await t('Dorota NIE głosuje za kogoś innego', () => assertFails(updateDoc(r(partner, 'r1'), { [`ratings.${STRANGER.uid}`]: 10 })));
await t('ocena spoza skali 1-10 odrzucona', () => assertFails(updateDoc(r(admin, 'r2'), { [`ratings.${ADMIN.uid}`]: 50 })));
await t('admin ocenia raz', () => assertSucceeds(updateDoc(r(admin, 'r2'), { [`ratings.${ADMIN.uid}`]: 10, averageRating: 10, ratingsCount: 1 })));
await t('admin też NIE zmienia oceny drugi raz', () => assertFails(updateDoc(r(admin, 'r2'), { [`ratings.${ADMIN.uid}`]: 2 })));

console.log('Nowe kolekcje Androida');
await t('napoje (drinkLogs)', () => assertSucceeds(setDoc(doc(partner, 'households', HH, 'drinkLogs', 'p2_2026-11-02'), { id: 'p2_2026-11-02', householdId: HH, profileId: 'p2', date: '2026-11-02', waterMl: 750, coffeeCups: 2, teaCups: 0 })));
await t('napoje: absurdalna wartość odrzucona', () => assertFails(setDoc(doc(partner, 'households', HH, 'drinkLogs', 'p2_2026-11-03'), { householdId: HH, profileId: 'p2', date: '2026-11-03', waterMl: 999999, coffeeCups: 0, teaCups: 0 })));
await t('obcy NIE zapisuje napojów', () => assertFails(setDoc(doc(stranger, 'households', HH, 'drinkLogs', 'x_2026-11-02'), { householdId: HH, profileId: 'x', date: '2026-11-02', waterMl: 0, coffeeCups: 0, teaCups: 0 })));
await t('harmonogram config/schedule (zapis+odczyt)', async () => {
  await assertSucceeds(setDoc(doc(partner, 'households', HH, 'config', 'schedule'), { householdId: HH, monday: { breakfastTime: '08:00' } }));
  await assertSucceeds(getDoc(doc(partner, 'households', HH, 'config', 'schedule')));
});
await t('pomiary (measurements)', () => assertSucceeds(setDoc(doc(partner, 'households', HH, 'measurements', 'm1'), { householdId: HH, profileId: 'p2', date: '2026-11-02', weightKg: 62.5 })));
await t('Dorota NIE zapisuje integracji OFF', () => assertFails(setDoc(doc(partner, 'households', HH, 'integrations', 'openfoodfacts'), { url: 'x' })));

console.log('Gospodarstwo — uprawnienia');
await t('Dorota NIE dopisuje się do adminEmails', async () => {
  const snap = await getDoc(doc(partner, 'households', HH));
  await assertFails(setDoc(doc(partner, 'households', HH), { ...snap.data(), adminEmails: [ADMIN.email, PARTNER.email] }));
});
await t('Android: Dorota zapisuje te same adminEmails (bez zmiany) — OK', () => assertSucceeds(updateDoc(doc(partner, 'households', HH), { adminEmails: [ADMIN.email], premiumEmails: [ADMIN.email, PARTNER.email], planTier: 'premium' })));
await t('Dorota zmienia nazwę gospodarstwa', () => assertSucceeds(updateDoc(doc(partner, 'households', HH), { name: 'Dom' })));
await t('admin zmienia premiumEmails', () => assertSucceeds(updateDoc(doc(admin, 'households', HH), { premiumEmails: [ADMIN.email] })));

console.log(`\nWynik: ${passed} OK, ${failed} błędów`);
await env.cleanup();
process.exit(failed ? 1 : 0);
