# PDF Freedom — plan de dezvoltare și jurnal de progres

Acest fișier este registrul principal al etapelor. La fiecare sesiune de lucru:
1. Citește acest fișier și verifică ultimul commit din `main`.
2. Continuă de la prima etapă care nu este marcată **COMPLETĂ**.
3. Nu marca o funcție ca terminată doar pentru că a fost scris codul: cere verificare prin compilare și teste relevante.
4. După fiecare etapă, actualizează bifele, jurnalul și secțiunea „Următorul pas”, apoi publică modificarea în GitHub.

## Legendă
- [x] Completă și verificată
- [~] În lucru
- [ ] Neîncepută sau neverificată

## Etape

### 0. Bază existentă și pregătire
- [x] Inventarierea funcțiilor deja existente în aplicație.
- [x] Stabilirea etapelor de dezvoltare și a acestui registru de progres.

### 1. Editare PDF și organizarea paginilor
- [ ] Editare directă a textului și imaginilor existente, păstrând formatarea cât permite formatul PDF.
- [ ] Inserare, înlocuire și redimensionare imagini.
- [~] Rotire pagina curentă: implementată ca export al unei copii PDF în care pagina selectată este rotită cu 90°; verificarea CI este în așteptare.
- [ ] Ștergere și reordonare pagini.
- [ ] Extragere pagini în PDF separat.
- [ ] Îmbinare PDF-uri.
- [ ] Împărțire PDF.
- [ ] Teste pentru operațiile de pagină și documente de probă.

### 2. Adnotări profesionale și semnături desenate
- [ ] Subliniere și tăiere cu linie.
- [ ] Notițe lipicioase și casete text.
- [ ] Ștampile.
- [ ] Desen cu stylus/deget și instrumente de adnotare coerente.
- [ ] Semnătură desenată sau tipărită.
- [ ] Salvare și export corect al adnotărilor.

### 3. OCR în limba română
- [ ] OCR pentru documente scanate și fotografii.
- [ ] Suport verificat pentru limba română și diacritice.
- [ ] Text OCR căutabil/selectabil sau exportabil.
- [ ] Teste pe documente românești reale, inclusiv diacritice.

### 4. Securitate PDF
- [ ] Parolă la deschidere.
- [ ] Setare/verificare permisiuni de copiere, imprimare și modificare.
- [ ] Redactare permanentă a conținutului sensibil (nu simplă acoperire vizuală).
- [ ] Semnături digitale bazate pe certificate, separat de semnătura desenată.
- [ ] Teste de validitate și interoperabilitate; documentarea limitărilor.

### 5. Conversii și formulare
- [ ] Export PDF în DOCX.
- [ ] Export PDF în XLSX.
- [ ] Export PDF în PPTX.
- [ ] Export PDF în imagini.
- [ ] Creare PDF din formatele suportate.
- [ ] Completare, validare, salvare și export formulare AcroForm.
- [ ] Evaluare și documentare suport XFA (dacă nu este fezabil, precizarea explicită a limitărilor).

### 6. Cloud și optimizare
- [ ] Integrare Google Drive.
- [ ] Integrare OneDrive.
- [ ] Integrare Dropbox.
- [ ] Optimizare pentru PDF-uri mari și multe pagini.
- [ ] Verificare funcționare offline pentru funcțiile locale.
- [ ] Verificare finală de stabilitate, accesibilitate și interfață.

## Cerințe de interfață și utilizare
- [~] La deschiderea unui PDF, documentul intră automat în modul fullscreen.
- [~] Meniu cu pictograma hamburger (trei linii) în colțul din dreapta sus, cu acces la instrumentele cititorului.
- [ ] Verificare CI și testare pe dispozitiv pentru fluxul fullscreen și meniu.

## Stare curentă

- **Etapa activă:** Etapa 1 — Editare PDF și organizarea paginilor.
- **Status:** În lucru — a început implementarea operațiilor de organizare a paginilor.
- **Ultima bază de cod identificată:** commit `ec7e73ffe1c86b2e8f8c25651b67c2496bc93fbf` (rotirea paginii curente și export într-o copie separată).
- **Ultima verificare cunoscută:** nu există încă o confirmare de testare pe dispozitiv fizic pentru această versiune. Verificarea CI a versiunii trebuie consultată înainte de a declara etapa curentă validată.
- **Următorul pas:** verificarea CI pentru exportul paginii rotite; apoi adăugarea operațiilor de ștergere/reordonare și extragere pagini.

## Jurnal de progres

- Registru inițial creat. Nicio funcție nouă din etapele 1–6 nu este declarată completă.

- Cerință UI: PDF-ul se deschide automat fullscreen; a fost adăugat buton hamburger în dreapta sus cu acțiuni pentru desen, evidențiere, undo, export și închiderea cititorului. Commit: `6c2a917d313123bb15f4ddcc7514dd87d7576366`. Validarea CI/dispozitiv este în așteptare.

- Etapa 1: adăugată comanda „Rotește pagina 90° și salvează copia”. Operația nu modifică PDF-ul original; produce un PDF nou și rotește numai pagina selectată. Commit: `ec7e73ffe1c86b2e8f8c25651b67c2496bc93fbf`. Verificare CI în așteptare.
