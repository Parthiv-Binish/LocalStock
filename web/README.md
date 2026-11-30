# LocalStock Web
React + Vite retail workspace.
- Products and sales stay in browser IndexedDB; no cloud business database.
- Barcode lookup sends only the barcode to the Render catalogue API.
- JSON backup/restore is local. Browser storage is not encrypted; use a trusted device and export backups.
- Run: npm install && npm run dev; build: npm run build.
- Optional VITE_CATALOG_API_URL; defaults to https://localstock-catalog-api.onrender.com.
- Payment methods are bookkeeping only; no UPI/card payment processing.
