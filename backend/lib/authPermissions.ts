import { FirebaseUser } from './firebase';
import { Household, MASTER_ADMIN_EMAIL } from '../types/diet';
import { doc, getDoc, updateDoc } from 'firebase/firestore';
import { db } from './firebase';

const LOCAL_PREMIUM_OVERRIDE_KEY = 'duodiet_premium_granted_emails';

export function getLocalGrantedPremiumEmails(): string[] {
  try {
    const raw = localStorage.getItem(LOCAL_PREMIUM_OVERRIDE_KEY);
    return raw ? JSON.parse(raw) : [];
  } catch {
    return [];
  }
}

export function saveLocalGrantedPremiumEmail(email: string, grant: boolean): void {
  try {
    const normalized = email.toLowerCase().trim();
    const current = getLocalGrantedPremiumEmails();
    let updated: string[];
    if (grant) {
      updated = Array.from(new Set([...current, normalized]));
    } else {
      updated = current.filter((e) => e !== normalized);
    }
    localStorage.setItem(LOCAL_PREMIUM_OVERRIDE_KEY, JSON.stringify(updated));
  } catch {
    // Ignore storage errors
  }
}

export interface UserAIPermission {
  isLoggedIn: boolean;
  isAdmin: boolean;
  isPremium: boolean;
  canUseAI: boolean;
  lockReason?: string;
}

export function checkUserAIPermissions(
  user: FirebaseUser | null,
  household: Household | null
): UserAIPermission {
  if (!user) {
    return {
      isLoggedIn: false,
      isAdmin: false,
      isPremium: false,
      canUseAI: false,
      lockReason: 'Funkcje sztucznej inteligencji (AI) są dostępne wyłącznie po zalogowaniu.',
    };
  }

  const userEmail = (user.email || '').toLowerCase().trim();
  const isMasterAdmin = userEmail === MASTER_ADMIN_EMAIL.toLowerCase();
  const isHouseholdOwner = Boolean(household && household.ownerId === user.uid);
  const isAdmin = isMasterAdmin || isHouseholdOwner || Boolean(household?.adminEmails?.includes(userEmail));

  // Premium status check:
  // 1. Master admin ALWAYS has premium
  if (isMasterAdmin) {
    return {
      isLoggedIn: true,
      isAdmin: true,
      isPremium: true,
      canUseAI: true,
    };
  }

  // 2. Household premium list
  const inHouseholdPremium = Boolean(
    household?.premiumEmails?.some((e) => e.toLowerCase().trim() === userEmail)
  );

  // 3. Local override list for admin grants
  const inLocalGrant = getLocalGrantedPremiumEmails().includes(userEmail);

  const isPremium = inHouseholdPremium || inLocalGrant;

  if (!isPremium) {
    return {
      isLoggedIn: true,
      isAdmin,
      isPremium: false,
      canUseAI: false,
      lockReason: `Brak aktywnego planu Premium. Tylko Administrator (${MASTER_ADMIN_EMAIL}) może przypisać dostęp do funkcji AI Twojemu kontu.`,
    };
  }

  return {
    isLoggedIn: true,
    isAdmin,
    isPremium: true,
    canUseAI: true,
  };
}

export async function setMemberPremiumStatus(
  householdId: string,
  targetEmail: string,
  grant: boolean
): Promise<void> {
  const normalized = targetEmail.toLowerCase().trim();
  saveLocalGrantedPremiumEmail(normalized, grant);

  if (!householdId || householdId.startsWith('guest_')) {
    return;
  }

  try {
    const hhRef = doc(db, 'households', householdId);
    const snap = await getDoc(hhRef);
    if (snap.exists()) {
      const data = snap.data();
      const currentList: string[] = Array.isArray(data.premiumEmails) ? data.premiumEmails : [];
      let updated: string[];
      if (grant) {
        updated = Array.from(new Set([...currentList, normalized]));
      } else {
        updated = currentList.filter((e) => e.toLowerCase().trim() !== normalized);
      }
      await updateDoc(hhRef, {
        premiumEmails: updated,
      });
    }
  } catch (err) {
    console.warn('Could not persist premium status to Firestore (fallback to local grant):', err);
  }
}
