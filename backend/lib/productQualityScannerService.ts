import { FoodProduct, IngredientAnalysis } from '../types/diet';
import { analyzeIngredients } from './aiClient';
import { saveFoodProduct } from './productDatabaseService';

export interface QueuedProductTask {
  productId: string;
  productName: string;
  brand?: string;
  category: string;
  ingredients: string;
  force: boolean;
  status: 'pending' | 'processing' | 'done' | 'failed';
  error?: string;
  enqueuedAt: number;
}

export interface ScannerQueueState {
  queue: QueuedProductTask[];
  isProcessing: boolean;
  isCyclicActive: boolean;
  currentTask: QueuedProductTask | null;
  totalProcessedSession: number;
  totalFailedSession: number;
  lastScanTimestamp: number | null;
  scannedProductsCount: number;
  missingAnalysisCount: number;
}

type QueueListener = (state: ScannerQueueState) => void;

class ProductQualityScannerManager {
  private queue: QueuedProductTask[] = [];
  private isProcessing = false;
  private isCyclicActive = true;
  private currentTask: QueuedProductTask | null = null;
  private totalProcessedSession = 0;
  private totalFailedSession = 0;
  private lastScanTimestamp: number | null = null;
  private scannedProductsCount = 0;
  private missingAnalysisCount = 0;
  private listeners: Set<QueueListener> = new Set();
  private cyclicTimer: any = null;
  private currentHouseholdId = 'hh_guest_demo';
  private latestProductsRef: FoodProduct[] = [];

  constructor() {
    try {
      const savedCyclic = localStorage.getItem('duodiet_cyclic_scanner_enabled');
      if (savedCyclic !== null) {
        this.isCyclicActive = savedCyclic === 'true';
      }
    } catch {}
  }

  public subscribe(listener: QueueListener): () => void {
    this.listeners.add(listener);
    listener(this.getState());
    return () => {
      this.listeners.delete(listener);
    };
  }

  private notify() {
    const state = this.getState();
    this.listeners.forEach((l) => {
      try {
        l(state);
      } catch (err) {
        console.error('Queue listener error:', err);
      }
    });
  }

  public getState(): ScannerQueueState {
    return {
      queue: [...this.queue],
      isProcessing: this.isProcessing,
      isCyclicActive: this.isCyclicActive,
      currentTask: this.currentTask ? { ...this.currentTask } : null,
      totalProcessedSession: this.totalProcessedSession,
      totalFailedSession: this.totalFailedSession,
      lastScanTimestamp: this.lastScanTimestamp,
      scannedProductsCount: this.scannedProductsCount,
      missingAnalysisCount: this.missingAnalysisCount,
    };
  }

  public isProductInQueue(productId: string): 'pending' | 'processing' | null {
    if (this.currentTask?.productId === productId) {
      return 'processing';
    }
    const inPending = this.queue.find((t) => t.productId === productId && t.status === 'pending');
    if (inPending) return 'pending';
    return null;
  }

  public setCyclicActive(active: boolean) {
    this.isCyclicActive = active;
    try {
      localStorage.setItem('duodiet_cyclic_scanner_enabled', String(active));
    } catch {}
    this.notify();

    if (active) {
      this.triggerCyclicScan();
    } else {
      if (this.cyclicTimer) {
        clearInterval(this.cyclicTimer);
        this.cyclicTimer = null;
      }
    }
  }

  public initCyclicScanner(householdId: string, products: FoodProduct[]) {
    this.currentHouseholdId = householdId;
    this.latestProductsRef = products;

    this.scannedProductsCount = products.length;
    this.missingAnalysisCount = products.filter(
      (p) => !p.ingredientAnalysis && p.ingredients && p.ingredients.trim().length > 3
    ).length;

    // Start interval if cyclic active and not running
    if (this.isCyclicActive && !this.cyclicTimer) {
      // First quick scan after 4 seconds
      setTimeout(() => {
        if (this.isCyclicActive) {
          this.triggerCyclicScan();
        }
      }, 4000);

      // Then every 45 seconds
      this.cyclicTimer = setInterval(() => {
        if (this.isCyclicActive) {
          this.triggerCyclicScan();
        }
      }, 45000);
    }
  }

  public updateProductsRef(products: FoodProduct[]) {
    this.latestProductsRef = products;
    this.scannedProductsCount = products.length;
    this.missingAnalysisCount = products.filter(
      (p) => !p.ingredientAnalysis && p.ingredients && p.ingredients.trim().length > 3
    ).length;
    this.notify();
  }

  /**
   * Skanuje bazę produktów i dodaje do kolejki TYLKO produkty,
   * które NIE zostały jeszcze ocenione przez AI.
   */
  public triggerCyclicScan(): number {
    this.lastScanTimestamp = Date.now();
    const products = this.latestProductsRef;
    if (!products || products.length === 0) {
      this.notify();
      return 0;
    }

    // Pozostałe produkty testuj TYLKO w przypadku gdy test nie został przeprowadzony
    const unanalyzedProducts = products.filter((p) => {
      const hasIngredients = Boolean(p.ingredients && p.ingredients.trim().length > 3);
      const isAlreadyTested = Boolean(
        p.ingredientAnalysis && typeof p.ingredientAnalysis.healthScore === 'number'
      );
      return hasIngredients && !isAlreadyTested;
    });

    this.missingAnalysisCount = unanalyzedProducts.length;

    let addedCount = 0;
    for (const prod of unanalyzedProducts) {
      if (!this.isProductInQueue(prod.id)) {
        this.queue.push({
          productId: prod.id,
          productName: prod.name,
          brand: prod.brand,
          category: prod.category,
          ingredients: prod.ingredients!.trim(),
          force: false,
          status: 'pending',
          enqueuedAt: Date.now(),
        });
        addedCount++;
      }
    }

    this.notify();

    if (addedCount > 0 && !this.isProcessing) {
      this.processNextInQueue();
    }

    return addedCount;
  }

  /**
   * Pozwala Administratorowi dodać produkt do kolejki z flagą `force: true`,
   * co wymusza ponowne przeprowadzenie testu jakości AI.
   */
  public enqueueProductForTesting(
    product: FoodProduct,
    householdId: string,
    force: boolean = false
  ): boolean {
    this.currentHouseholdId = householdId;
    if (!product.ingredients || product.ingredients.trim().length <= 3) {
      return false;
    }

    // Jeśli to nie jest wymuszony re-test administratora, sprawdzamy czy nie jest już oceniony
    if (!force && product.ingredientAnalysis && typeof product.ingredientAnalysis.healthScore === 'number') {
      return false;
    }

    // Jeśli już w kolejce jako pending, zaktualizuj na force jeśli admin tego zażądał
    const existingIdx = this.queue.findIndex((t) => t.productId === product.id && t.status === 'pending');
    if (existingIdx >= 0) {
      if (force) {
        this.queue[existingIdx].force = true;
      }
      return true;
    }

    // Dodaj na początek kolejki jeśli to wymuszony re-test admina
    const task: QueuedProductTask = {
      productId: product.id,
      productName: product.name,
      brand: product.brand,
      category: product.category,
      ingredients: product.ingredients.trim(),
      force,
      status: 'pending',
      enqueuedAt: Date.now(),
    };

    if (force) {
      this.queue.unshift(task);
    } else {
      this.queue.push(task);
    }

    this.notify();

    if (!this.isProcessing) {
      this.processNextInQueue();
    }

    return true;
  }

  /**
   * Administrator: Wymusza ponowne przetestowanie wszystkich produktów z bazy
   */
  public forceReanalyzeAll(products: FoodProduct[], householdId: string): number {
    this.currentHouseholdId = householdId;
    let count = 0;
    for (const prod of products) {
      if (prod.ingredients && prod.ingredients.trim().length > 3) {
        this.enqueueProductForTesting(prod, householdId, true);
        count++;
      }
    }
    return count;
  }

  public clearQueue() {
    this.queue = [];
    this.notify();
  }

  private async processNextInQueue() {
    if (this.queue.length === 0) {
      this.isProcessing = false;
      this.currentTask = null;
      this.notify();
      return;
    }

    this.isProcessing = true;
    const task = this.queue.shift()!;
    task.status = 'processing';
    this.currentTask = task;
    this.notify();

    try {
      // Wywołaj analizę AI (z zachowaniem promptu i reguł jakości)
      const analysis: IngredientAnalysis = await analyzeIngredients(task.ingredients);

      // Znajdź aktualny produkt w pamięci referencyjnej
      const targetProduct = this.latestProductsRef.find((p) => p.id === task.productId);
      if (targetProduct) {
        const updatedProduct: FoodProduct = {
          ...targetProduct,
          ingredientAnalysis: analysis,
          updatedAt: new Date().toISOString(),
        };

        // Zapisz do bazy danych Firestore
        await saveFoodProduct(this.currentHouseholdId, updatedProduct);

        // Zaktualizuj lokalną referencję
        const idx = this.latestProductsRef.findIndex((p) => p.id === task.productId);
        if (idx >= 0) {
          this.latestProductsRef[idx] = updatedProduct;
        }
      }

      task.status = 'done';
      this.totalProcessedSession++;
    } catch (err: any) {
      console.warn(`[QualityQueue] Błąd testu AI dla produktu ${task.productName}:`, err);
      task.status = 'failed';
      task.error = err.message || 'Błąd analizy';
      this.totalFailedSession++;
    } finally {
      this.currentTask = null;
      this.notify();

      // Pacing / throttling: 1600ms odstępu między kolejnymi analizami w kolejce,
      // aby nie przekraczać limitów zapytań Gemini API.
      setTimeout(() => {
        this.processNextInQueue();
      }, 1600);
    }
  }

  public cleanup() {
    if (this.cyclicTimer) {
      clearInterval(this.cyclicTimer);
      this.cyclicTimer = null;
    }
    this.listeners.clear();
  }
}

export const productQualityScanner = new ProductQualityScannerManager();
