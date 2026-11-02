import { DietProfile, Recipe, MealPlan, ShoppingItem, WeightLog, FoodProduct, ReceiptRecord, PantryItem } from '../types/diet';

// Czyste tablice startowe – aplikacja ładuje dane bezpośrednio z Firebase Firestore
export const defaultProducts: FoodProduct[] = [];
export const defaultRecipes: Recipe[] = [];

export function getStarterProfiles(householdId: string): DietProfile[] {
  return [
    {
      id: 'profile_a',
      householdId,
      name: 'Przemek',
      role: 'owner',
      gender: 'male',
      age: 32,
      weight: 84.5,
      height: 184,
      targetKcal: 2800,
      targetProtein: 175,
      targetFat: 85,
      targetCarbs: 330,
      goal: 'bulk',
      activityLevel: 'Trening siłowy 4x w tyg + 8k kroków',
      avatarColor: '#2563eb',
      isChild: false,
    },
    {
      id: 'profile_b',
      householdId,
      name: 'Anna',
      role: 'partner',
      gender: 'female',
      age: 29,
      weight: 63.2,
      height: 168,
      targetKcal: 1800,
      targetProtein: 120,
      targetFat: 55,
      targetCarbs: 205,
      goal: 'cut',
      activityLevel: 'Pilates 3x w tyg + praca biurowa',
      avatarColor: '#ec4899',
      isChild: false,
      hideWeightFromPartner: false,
      hideMeasurementsFromPartner: false,
    },
  ];
}

export function getStarterRecipes(householdId: string, authorId: string): Recipe[] {
  return defaultRecipes;
}

export function getStarterMealPlan(householdId: string): MealPlan | null {
  return null;
}

export function getStarterShoppingItems(householdId: string): ShoppingItem[] {
  return [];
}

export function getStarterWeightLogs(householdId: string): WeightLog[] {
  return [];
}

export function getStarterReceipts(householdId: string): ReceiptRecord[] {
  return [];
}

export function getStarterPantryItems(householdId: string): PantryItem[] {
  return [];
}

