# DuoDiet - Natywna Aplikacja Mobilna Android (Jetpack Compose)

Oficjalny natywny port aplikacji **DuoDiet AI** na system Android, zbudowany w technologii **Kotlin + Jetpack Compose + Material 3** z zachowaniem bazy danych **Cloud Firestore** oraz zaawansowanego silnika kulinarno-dietetycznego **Gemini AI**.

---

## 📱 Architektura Projektu

Projekt został przygotowany w architekturze **MVVM / Clean Architecture** zgodnie z najnowszymi wytycznymi Google:

```
DuoDiet/
├── gradle/
│   ├── libs.versions.toml             # Gradle Version Catalog (Kotlin 2.0, Compose BOM, Firebase)
│   └── wrapper/
│       └── gradle-wrapper.properties  # Gradle 8.10.2
├── build.gradle.kts                   # Główna konfiguracja projektu
├── settings.gradle.kts                # Moduły projektu (:app)
│
├── backend/                           # Serwer AI (Opcja A - Node.js/Express mikroserwis)
│   ├── server.ts                      # Endpointy API dla Gemini AI i Open Food Facts
│   ├── aiRouter.ts                    # Kompletny silnik promptów Gemini (OCR, lodówka, przepisy)
│   ├── package.json
│   ├── Dockerfile                     # Gotowy kontener do wdrożenia na Cloud Run / Render
│   └── README.md
│
└── app/                               # Natywna aplikacja Android
    ├── build.gradle.kts               # Zależności: Compose, Firebase Firestore/Auth, Retrofit, Coil
    ├── google-services.json           # Konfiguracja Firebase dla Androida
    └── src/main/
        ├── AndroidManifest.xml
        └── java/com/duodiet/app/
            ├── DuoDietApplication.kt  # Inicjalizacja Firebase i bazy Firestore
            ├── MainActivity.kt        # Główny punkt wejścia, nawigacja dolna (BottomNav)
            ├── data/
            │   ├── model/DietModels.kt       # Modele: Recipe, MealPlan, PortionInstruction, Household...
            │   ├── remote/                   # Klient Retrofit (DuoDietApiService, ApiClient)
            │   └── repository/
            │       ├── FirestoreRepository.kt # Strumienie Flow i operacje w czasie rzeczywistym
            │       └── StarterData.kt         # Przykładowe dane startowe / tryb offline
            ├── domain/
            │   └── engine/PotCalculator.kt    # Autorski algorytm przeliczania garnka i wyrównywaczy
            └── ui/
                ├── theme/                     # Szata graficzna (Emerald, Teal, Dark/Light mode)
                ├── navigation/Screen.kt       # Definicje tras nawigacji
                ├── components/                # Karty porcji, baner garnka wspólnego, chipy makro
                └── screens/
                    ├── planner/PlannerScreen.kt       # Planer posiłków & Garnek Wspólny
                    ├── recipes/RecipesBookScreen.kt   # Książka przepisów & filtry
                    ├── fridge/FridgePantryScreen.kt   # Wirtualna lodówka & Co ugotować z lodówki
                    ├── shopping/ShoppingListScreen.kt # Lista zakupów z podziałem na działy
                    ├── profiles/ProfilesScreen.kt     # Profile domowników & cele makro
                    └── chat/GeminiChatSheet.kt        # Asystent AI Gemini
```

---

## 🚀 Jak uruchomić projekt w Android Studio

1. Uruchom **Android Studio**.
2. Wybierz **Open** i wskaż folder projektu: `c:\Users\przem\StudioProjects\DuoDiet`.
3. Android Studio automatycznie pobierze zależności przez Gradle i zsynchronizuje projekt.
4. Wybierz emulator telefonu lub podłącz fizyczny telefon z włączonym debugowaniem USB i kliknij **Run** (zielony trójkąt ▶).

---

## ⚡ Uruchomienie mikroserwisu AI (Backend)

Silnik zapytań do modeli Gemini oraz wyszukiwania w Open Food Facts znajduje się w katalogu `backend/`:

```bash
cd backend
npm install
npm start
```

* **Dla emulatora Androida**: Aplikacja domyślnie łączy się z adresem `http://10.0.2.2:3000/`.
* **Dla fizycznego telefonu**: Zmień adres `baseUrl` w pliku `ApiClient.kt` na IP swojego komputera w sieci Wi-Fi (np. `http://192.168.1.150:3000/`) lub wdróż folder `backend/` na darmowy Google Cloud Run / Render za pomocą dołączonego pliku `Dockerfile`.

---

## 🔒 Baza danych i uprawnienia

* Aplikacja łączy się bezpośrednio z Twoją bazą **Cloud Firestore** (`gen-lang-client-0442379515`) z dedykowanym identyfikatorem bazy `ai-studio-8bd21886-7ab2-4227-a213-d4bd4d8d2032`.
* Dane przepisów, lodówki i planów posiłków synchronizują się w czasie rzeczywistym między wersją przeglądarkową a aplikacją na telefonie.
