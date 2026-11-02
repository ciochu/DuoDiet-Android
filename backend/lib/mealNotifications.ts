import { MealPlan } from '../types/diet';

/**
 * DuoDiet AI - Meal Notifications System
 * Handles web browser notifications, scheduled meal alerts, and in-app mealtime countdowns.
 */

export interface MealNotificationSettings {
  enabled: boolean;
  soundEnabled: boolean;
  leadTimeMinutes: number; // e.g. 15 minutes before mealtime
  times: {
    breakfast: string; // "08:00"
    lunch: string;     // "13:30"
    dinner: string;    // "19:00"
    snack: string;     // "16:30"
  };
}

const STORAGE_KEY = 'duodiet_meal_notifications';

export const DEFAULT_NOTIFICATION_SETTINGS: MealNotificationSettings = {
  enabled: false,
  soundEnabled: true,
  leadTimeMinutes: 15,
  times: {
    breakfast: '08:00',
    lunch: '13:30',
    snack: '16:30',
    dinner: '19:00',
  },
};

export function getNotificationSettings(): MealNotificationSettings {
  try {
    const raw = localStorage.getItem(STORAGE_KEY);
    if (!raw) return DEFAULT_NOTIFICATION_SETTINGS;
    return { ...DEFAULT_NOTIFICATION_SETTINGS, ...JSON.parse(raw) };
  } catch {
    return DEFAULT_NOTIFICATION_SETTINGS;
  }
}

export function saveNotificationSettings(settings: MealNotificationSettings): void {
  localStorage.setItem(STORAGE_KEY, JSON.stringify(settings));
}

// Play a pleasant ambient sound using Web Audio API (no external MP3 file needed)
export function playChimeSound(): void {
  try {
    const AudioContextClass = window.AudioContext || (window as any).webkitAudioContext;
    if (!AudioContextClass) return;
    const ctx = new AudioContextClass();

    const now = ctx.currentTime;
    const osc1 = ctx.createOscillator();
    const osc2 = ctx.createOscillator();
    const gain = ctx.createGain();

    osc1.type = 'sine';
    osc1.frequency.setValueAtTime(587.33, now); // D5
    osc1.frequency.exponentialRampToValueAtTime(880.0, now + 0.15); // A5

    osc2.type = 'triangle';
    osc2.frequency.setValueAtTime(440.0, now); // A4
    osc2.frequency.exponentialRampToValueAtTime(659.25, now + 0.2); // E5

    gain.gain.setValueAtTime(0.001, now);
    gain.gain.linearRampToValueAtTime(0.18, now + 0.05);
    gain.gain.exponentialRampToValueAtTime(0.001, now + 0.6);

    osc1.connect(gain);
    osc2.connect(gain);
    gain.connect(ctx.destination);

    osc1.start(now);
    osc2.start(now);
    osc1.stop(now + 0.6);
    osc2.stop(now + 0.6);
  } catch (e) {
    console.warn('Audio chime not allowed or failed:', e);
  }
}

export async function requestNotificationPermission(): Promise<boolean> {
  if (!('Notification' in window)) {
    return false;
  }
  if (Notification.permission === 'granted') {
    return true;
  }
  if (Notification.permission !== 'denied') {
    const perm = await Notification.requestPermission();
    return perm === 'granted';
  }
  return false;
}

export function triggerSystemNotification(title: string, body: string): void {
  const settings = getNotificationSettings();
  if (settings.soundEnabled) {
    playChimeSound();
  }

  if ('Notification' in window && Notification.permission === 'granted') {
    try {
      new Notification(title, {
        body,
        icon: '/favicon.ico',
        badge: '/favicon.ico',
      });
    } catch {
      // Fallback
    }
  }
}

export interface NextMealCountdown {
  mealType: string;
  mealLabel: string;
  timeStr: string;
  minutesRemaining: number;
  formattedCountdown: string;
  isSoon: boolean;
  recipeTitle?: string;
  planId?: string;
}

export function getNextScheduledMeal(mealPlans?: MealPlan[]): NextMealCountdown | null {
  const settings = getNotificationSettings();
  const now = new Date();
  const currentMinutes = now.getHours() * 60 + now.getMinutes();
  const todayStr = now.toISOString().split('T')[0];

  const labels: Record<string, string> = {
    breakfast: 'Śniadanie',
    lunch: 'Obiad',
    snack: 'Przekąska',
    dinner: 'Kolacja',
  };

  // If mealPlans provided, check today's planned meals first
  if (mealPlans && mealPlans.length > 0) {
    const todayPlans = mealPlans
      .filter((p) => p.date === todayStr && !p.isEaten)
      .map((p) => {
        const time = p.scheduledTime || (settings.times as any)[p.mealType] || '13:00';
        const [h, m] = time.split(':').map(Number);
        const totalMinutes = (isNaN(h) ? 13 : h) * 60 + (isNaN(m) ? 0 : m);
        return {
          planId: p.id,
          mealType: p.mealType,
          recipeTitle: p.recipeTitle,
          time,
          totalMinutes,
        };
      })
      .sort((a, b) => a.totalMinutes - b.totalMinutes);

    // Look for next upcoming plan today
    const upcomingPlan = todayPlans.find((p) => p.totalMinutes > currentMinutes);
    if (upcomingPlan) {
      const minutesDiff = upcomingPlan.totalMinutes - currentMinutes;
      const hours = Math.floor(minutesDiff / 60);
      const mins = minutesDiff % 60;
      const formattedCountdown = hours > 0 ? `${hours}h ${mins}m` : `${mins} min`;

      return {
        mealType: upcomingPlan.mealType,
        mealLabel: labels[upcomingPlan.mealType] || upcomingPlan.mealType,
        recipeTitle: upcomingPlan.recipeTitle,
        planId: upcomingPlan.planId,
        timeStr: upcomingPlan.time,
        minutesRemaining: minutesDiff,
        formattedCountdown,
        isSoon: minutesDiff <= settings.leadTimeMinutes,
      };
    }
  }

  // Fallback to static times
  const scheduleList = [
    { type: 'breakfast', time: settings.times.breakfast },
    { type: 'lunch', time: settings.times.lunch },
    { type: 'snack', time: settings.times.snack },
    { type: 'dinner', time: settings.times.dinner },
  ]
    .map((item) => {
      const [h, m] = item.time.split(':').map(Number);
      return {
        ...item,
        totalMinutes: h * 60 + m,
      };
    })
    .sort((a, b) => a.totalMinutes - b.totalMinutes);

  // Find next meal today
  let next = scheduleList.find((item) => item.totalMinutes > currentMinutes);

  let minutesDiff: number;
  if (next) {
    minutesDiff = next.totalMinutes - currentMinutes;
  } else {
    // Wrap to first meal tomorrow
    next = scheduleList[0];
    minutesDiff = 24 * 60 - currentMinutes + next.totalMinutes;
  }

  const hours = Math.floor(minutesDiff / 60);
  const mins = minutesDiff % 60;
  const formattedCountdown = hours > 0 ? `${hours}h ${mins}m` : `${mins} min`;

  return {
    mealType: next.type,
    mealLabel: labels[next.type] || next.type,
    timeStr: next.time,
    minutesRemaining: minutesDiff,
    formattedCountdown,
    isSoon: minutesDiff <= settings.leadTimeMinutes,
  };
}

/**
 * Checks today's meal plans and fires a local browser notification
 * if current time matches the scheduled meal time (taking leadTime into account).
 * Prevents repeat notifications for the same plan on the same day.
 */
export function checkAndNotifyMealPlans(
  mealPlans: MealPlan[],
  forceTest = false
): { plan: MealPlan; timeStr: string; minutesRemaining: number } | null {
  const settings = getNotificationSettings();
  if (!settings.enabled && !forceTest) {
    return null;
  }

  const now = new Date();
  const todayStr = now.toISOString().split('T')[0];
  const currentMinutes = now.getHours() * 60 + now.getMinutes();

  const labels: Record<string, string> = {
    breakfast: 'Śniadanie',
    lunch: 'Obiad (Wspólny garnek)',
    snack: 'Przekąska',
    dinner: 'Kolacja',
  };

  const todayPlans = (mealPlans || []).filter(
    (p) => p.date === todayStr && !p.isEaten
  );

  for (const plan of todayPlans) {
    const timeStr =
      plan.scheduledTime ||
      (settings.times as any)[plan.mealType] ||
      '13:00';
    const [h, m] = timeStr.split(':').map(Number);
    const targetMinutes = (isNaN(h) ? 13 : h) * 60 + (isNaN(m) ? 0 : m);
    const diff = targetMinutes - currentMinutes;

    // Trigger window: between leadTimeMinutes before the meal and 10 minutes past the meal
    const isInWindow = diff <= settings.leadTimeMinutes && diff >= -10;

    if (isInWindow || forceTest) {
      const storageKey = `duodiet_notified_${plan.id}_${todayStr}`;
      const alreadyNotified = localStorage.getItem(storageKey);

      if (!alreadyNotified || forceTest) {
        localStorage.setItem(storageKey, new Date().toISOString());

        const mealLabel = labels[plan.mealType] || plan.mealType;
        const timeNote =
          diff > 0
            ? `za ${diff} min (o godz. ${timeStr})`
            : diff === 0
            ? `właśnie teraz (godz. ${timeStr})`
            : `o godz. ${timeStr}`;

        triggerSystemNotification(
          `🔔 Pora na ${mealLabel}!`,
          `Zaplanowane danie: "${plan.recipeTitle}" ${timeNote}. Kliknij, aby otworzyć plan i sprawdzić gramatury!`
        );

        return {
          plan,
          timeStr,
          minutesRemaining: diff,
        };
      }
    }
  }

  return null;
}

export function testMealPlanNotification(plan: MealPlan, customTime?: string): void {
  const labels: Record<string, string> = {
    breakfast: 'Śniadanie',
    lunch: 'Obiad',
    snack: 'Przekąska',
    dinner: 'Kolacja',
  };
  const time = customTime || plan.scheduledTime || '13:30';
  const label = labels[plan.mealType] || plan.mealType;

  triggerSystemNotification(
    `🔔 Test Powiadomienia: Pora na ${label}!`,
    `Plan: "${plan.recipeTitle}" zaplanowany na ${time}. Składniki zostaną zdjęte z lodówki po pierwszym zjedzeniu.`
  );
}

