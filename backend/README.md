# DuoDiet AI Backend Microservice

Lekki mikroserwis Node.js/Express obsługujący:
1. Wszystkie operacje AI z Gemini (`/api/ai/*`): analiza lodówki, OCR paragonów, przeliczanie porcji, czat.
2. Proxy zapytań do bazy Open Food Facts (`/api/products/search`) z poprawnym nagłówkiem User-Agent.

## Uruchomienie lokalne:
```bash
cd backend
npm install
# Utwórz plik .env z GEMINI_API_KEY="..."
npm start
```

Serwer uruchomi się na porcie `3000`. W emulatorze Androida jest on dostępny pod adresem: `http://10.0.2.2:3000/`.

## Wdrożenie w chmurze (Cloud Run / Render / Railway):
Możesz wdrożyć ten folder za pomocą dołączonego `Dockerfile` na darmowy plan Google Cloud Run lub Render.com, ustawiając zmienną środowiskową `GEMINI_API_KEY`.
