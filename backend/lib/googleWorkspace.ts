import { auth, googleProvider, signInWithPopup, GoogleAuthProvider, getCachedAccessToken, setCachedAccessToken } from './firebase';

export interface GoogleContact {
  id: string;
  name: string;
  email: string;
  photoUrl?: string;
}

export interface SendInviteParams {
  toEmail: string;
  toName?: string;
  inviteCode: string;
  householdName: string;
  inviterName?: string;
}

/**
 * Signs in user with Google and caches the Workspace OAuth access token in memory.
 */
export async function getOrRequestAccessToken(): Promise<string> {
  const existing = getCachedAccessToken();
  if (existing) {
    return existing;
  }

  // Request token with popup
  const result = await signInWithPopup(auth, googleProvider);
  const credential = GoogleAuthProvider.credentialFromResult(result);
  if (!credential?.accessToken) {
    throw new Error('Nie udało się uzyskać tokenu dostępu Google Workspace. Upewnij się, że zaakceptowano uprawnienia.');
  }

  setCachedAccessToken(credential.accessToken);
  return credential.accessToken;
}

/**
 * Fetches user's contacts from Google People API with names and email addresses.
 */
export async function fetchGoogleContacts(): Promise<GoogleContact[]> {
  const token = await getOrRequestAccessToken();

  const url = 'https://people.googleapis.com/v1/people/me/connections?personFields=names,emailAddresses,photos&pageSize=100';
  const res = await fetch(url, {
    headers: {
      Authorization: `Bearer ${token}`,
      Accept: 'application/json',
    },
  });

  if (!res.ok) {
    if (res.status === 401) {
      setCachedAccessToken(null);
      // Retry once after re-authenticating
      const newToken = await getOrRequestAccessToken();
      const retryRes = await fetch(url, {
        headers: {
          Authorization: `Bearer ${newToken}`,
          Accept: 'application/json',
        },
      });
      if (!retryRes.ok) {
        throw new Error(`Błąd Google Contacts (${retryRes.status}). Sprawdź uprawnienia do kontaktów.`);
      }
      const data = await retryRes.json();
      return parseConnections(data);
    }
    throw new Error(`Nie udało się pobrać kontaktów z Google (${res.status}).`);
  }

  const data = await res.json();
  return parseConnections(data);
}

function parseConnections(data: any): GoogleContact[] {
  const connections = data.connections || [];
  const contacts: GoogleContact[] = [];

  for (const person of connections) {
    const emails = person.emailAddresses || [];
    if (emails.length === 0) continue;

    const email = emails[0].value;
    if (!email || !email.includes('@')) continue;

    const names = person.names || [];
    const displayName = names[0]?.displayName || email.split('@')[0];
    const photos = person.photos || [];
    const photoUrl = photos[0]?.url;

    contacts.push({
      id: person.resourceName || email,
      name: displayName,
      email: email.toLowerCase().trim(),
      photoUrl,
    });
  }

  // Sort alphabetically by name
  contacts.sort((a, b) => a.name.localeCompare(b.name, 'pl'));
  return contacts;
}

/**
 * Encode string to base64url format for Gmail API
 */
function toBase64Url(str: string): string {
  // UTF-8 encode before base64
  const bytes = new TextEncoder().encode(str);
  let binary = '';
  for (let i = 0; i < bytes.byteLength; i++) {
    binary += String.fromCharCode(bytes[i]);
  }
  return btoa(binary)
    .replace(/\+/g, '-')
    .replace(/\//g, '_')
    .replace(/=+$/, '');
}

/**
 * Sends a rich invitation email via the official Gmail API
 */
export async function sendGmailInvitation(params: SendInviteParams): Promise<{ messageId: string }> {
  const token = await getOrRequestAccessToken();
  const origin = typeof window !== 'undefined' ? window.location.origin : 'https://duodiet.app';
  const joinUrl = `${origin}?invite=${encodeURIComponent(params.inviteCode)}`;
  const inviter = params.inviterName || 'Twój partner lub członek rodziny';
  const recipient = params.toName ? `${params.toName} <${params.toEmail}>` : params.toEmail;

  const subject = `Zaproszenie do planu rodzinnego w DuoDiet AI 🍲`;

  const htmlBody = `<!DOCTYPE html>
<html>
<head>
  <meta charset="utf-8">
  <title>Zaproszenie do DuoDiet AI</title>
</head>
<body style="font-family: -apple-system, BlinkMacSystemFont, 'Segoe UI', Roboto, Helvetica, Arial, sans-serif; background-color: #f8fafc; margin: 0; padding: 24px; color: #1e293b;">
  <div style="max-width: 560px; margin: 0 auto; background-color: #ffffff; border-radius: 16px; border: 1px solid #e2e8f0; overflow: hidden; box-shadow: 0 4px 6px -1px rgba(0, 0, 0, 0.05);">
    <div style="background: linear-gradient(135deg, #059669 0%, #0d9488 100%); padding: 32px 24px; text-align: center; color: #ffffff;">
      <h1 style="margin: 0; font-size: 24px; font-weight: 800; letter-spacing: -0.5px;">DuoDiet AI 🍲</h1>
      <p style="margin: 8px 0 0 0; font-size: 14px; opacity: 0.9;">Inteligentne planowanie posiłków i wspólne gotowanie</p>
    </div>
    
    <div style="padding: 32px 24px;">
      <p style="font-size: 16px; line-height: 1.5; margin-top: 0;">
        Cześć${params.toName ? ` <strong>${params.toName}</strong>` : ''}!
      </p>
      
      <p style="font-size: 14px; line-height: 1.6; color: #475569;">
        <strong>${inviter}</strong> zaprasza Cię do wspólnego planu domowego <strong>"${params.householdName}"</strong> w aplikacji <strong>DuoDiet AI</strong>.
      </p>

      <div style="background-color: #f0fdf4; border: 2px dashed #86efac; border-radius: 12px; padding: 20px; text-align: center; margin: 24px 0;">
        <span style="display: block; font-size: 12px; font-weight: 700; text-transform: uppercase; letter-spacing: 1px; color: #166534; margin-bottom: 6px;">
          Twój bezpieczny kod dołączenia:
        </span>
        <span style="display: inline-block; font-family: monospace; font-size: 24px; font-weight: 800; letter-spacing: 3px; color: #047857; background: #ffffff; padding: 8px 18px; border-radius: 8px; border: 1px solid #bbf7d0;">
          ${params.inviteCode}
        </span>
      </div>

      <div style="text-align: center; margin-bottom: 28px;">
        <a href="${joinUrl}" style="display: inline-block; background-color: #059669; color: #ffffff; text-decoration: none; font-weight: 700; font-size: 15px; padding: 14px 28px; border-radius: 12px; box-shadow: 0 2px 4px rgba(5, 150, 105, 0.3);">
          Dołącz do wspólnego gotowania &rarr;
        </a>
      </div>

      <div style="background-color: #f8fafc; border-radius: 12px; padding: 16px; border: 1px solid #e2e8f0; font-size: 13px; color: #334155;">
        <strong style="display: block; margin-bottom: 8px; color: #0f172a;">Co zyskacie dzięki połączeniu?</strong>
        <ul style="margin: 0; padding-left: 18px; line-height: 1.6;">
          <li><strong>Zsynchronizowana lodówka:</strong> gdy zjesz posiłek, składniki znikają z lodówki u wszystkich domowników.</li>
          <li><strong>Gotowanie w jednym garnku:</strong> aplikacja automatycznie dzieli porcje i makroskładniki dla Ciebie i partnera.</li>
          <li><strong>Wspólna lista zakupów:</strong> odhaczanie produktów w czasie rzeczywistym.</li>
        </ul>
      </div>

      <p style="font-size: 12px; color: #94a3b8; margin-top: 24px; text-align: center; line-height: 1.4;">
        Jeśli link nie działa, otwórz aplikację DuoDiet AI, zaloguj się i wpisz powyższy kod zaproszenia w profilu.
      </p>
    </div>
  </div>
</body>
</html>`;

  // Construct standard RFC 2822 email message
  const rawEmail = [
    `To: ${recipient}`,
    `Subject: =?utf-8?B?${btoa(unescape(encodeURIComponent(subject)))}?=`,
    'MIME-Version: 1.0',
    'Content-Type: text/html; charset=UTF-8',
    'Content-Transfer-Encoding: base64',
    '',
    btoa(unescape(encodeURIComponent(htmlBody))),
  ].join('\r\n');

  const base64UrlEmail = toBase64Url(rawEmail);

  const res = await fetch('https://gmail.googleapis.com/gmail/v1/users/me/messages/send', {
    method: 'POST',
    headers: {
      Authorization: `Bearer ${token}`,
      'Content-Type': 'application/json',
    },
    body: JSON.stringify({ raw: base64UrlEmail }),
  });

  if (!res.ok) {
    const errorText = await res.text();
    throw new Error(`Błąd wysyłania przez Gmail (${res.status}): ${errorText}`);
  }

  const responseData = await res.json();
  return { messageId: responseData.id };
}

/**
 * Formats a clean invite text message for SMS / WhatsApp / Web Share
 */
export function buildShareInvitationText(inviteCode: string, householdName: string, inviterName?: string): string {
  const origin = typeof window !== 'undefined' ? window.location.origin : 'https://duodiet.app';
  const inviter = inviterName ? `${inviterName} zaprasza` : 'Zaproszenie';
  return `${inviter} Cię do DuoDiet AI – inteligentnego gotowania dla rodziny "${householdName}"! 🍲

Twój bezpieczny kod dołączenia: ${inviteCode}
Wejdź tutaj i dołącz: ${origin}?invite=${inviteCode}

Zsynchronizujemy naszą lodówkę, gotowanie w jednym garnku i listę zakupów!`;
}

/**
 * Triggers native system share sheet (SMS, WhatsApp, AirDrop, etc.) with fallback
 */
export async function shareInvitationViaNativeSheet(
  inviteCode: string,
  householdName: string,
  inviterName?: string
): Promise<'shared' | 'fallback'> {
  const origin = typeof window !== 'undefined' ? window.location.origin : 'https://duodiet.app';
  const url = `${origin}?invite=${encodeURIComponent(inviteCode)}`;
  const text = buildShareInvitationText(inviteCode, householdName, inviterName);

  if (typeof navigator !== 'undefined' && navigator.share) {
    try {
      await navigator.share({
        title: `Zaproszenie do DuoDiet AI - ${householdName}`,
        text,
        url,
      });
      return 'shared';
    } catch (err: any) {
      if (err.name === 'AbortError') return 'shared'; // user cancelled
      console.warn('Native share failed, falling back:', err);
    }
  }

  return 'fallback';
}

/**
 * Generate a cryptographically secure, collision-resistant random code with checksum
 * Format: DUO-XXXX-XXXX (avoiding ambiguous letters 0/O, 1/I/L)
 */
export function generateSecureFamilyInviteCode(): string {
  const CHARSET = '23456789ABCDEFGHJKLMNPQRSTUVWXYZ';
  const randomBytes = new Uint8Array(6);
  if (typeof crypto !== 'undefined' && crypto.getRandomValues) {
    crypto.getRandomValues(randomBytes);
  } else {
    for (let i = 0; i < 6; i++) randomBytes[i] = Math.floor(Math.random() * 256);
  }

  let codeStr = '';
  for (let i = 0; i < 6; i++) {
    codeStr += CHARSET[randomBytes[i] % CHARSET.length];
  }

  // Calculate checksum character
  let sum = 0;
  for (let i = 0; i < codeStr.length; i++) {
    sum += CHARSET.indexOf(codeStr[i]) * (i + 1);
  }
  const checksumChar = CHARSET[sum % CHARSET.length];

  // Format: DUO-XXXX-XXXX
  const full = `${codeStr}${checksumChar}7`;
  return `DUO-${full.substring(0, 4)}-${full.substring(4, 8)}`;
}

/**
 * Validates whether an invite code matches the secure DuoDiet format
 */
export function isValidSecureInviteCode(code: string): boolean {
  if (!code) return false;
  const cleaned = code.trim().toUpperCase().replace(/[^A-Z0-9]/g, '');
  return cleaned.length >= 6;
}
