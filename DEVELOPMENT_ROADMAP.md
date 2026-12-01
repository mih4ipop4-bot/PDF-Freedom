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
- [~] Inserare imagine: adăugată pe pagina curentă, centrată, cu păstrarea proporțiilor, dimensiune reglabilă (10–80%) și poziționare orizontală/verticală; export într-o copie.
- [~] Înlocuire imagine: adăugată înlocuirea unei imagini XObject încorporate direct în resursele paginii; utilizatorul selectează imaginea și un fișier nou, iar rezultatul este salvat ca o copie. Imaginile aflate doar în interiorul Form XObjects sau măștilor complexe nu sunt încă enumerate/înlocuite.
- [~] Rotire pagina curentă: implementată ca export al unei copii PDF în care pagina selectată este rotită cu 90°; CI a trecut, testarea pe dispozitiv și testele funcționale dedicate rămân de făcut.
- [~] Ștergere și reordonare pagini: adăugate în meniul fullscreen ca exporturi într-o copie nouă; build-ul și testele unitare CI au trecut în run `46595351074` pe un commit ulterior care conținea aceleași modificări; testarea funcțională pe PDF-uri și pe dispozitiv rămâne necesară.
- [~] Extragere pagina curentă într-un PDF separat: implementată; build-ul și testele unitare CI au trecut în run `46595351074`; testarea funcțională și pe dispozitiv rămâne necesară.
- [~] Îmbinare PDF-uri: adăugată selecția multiplă și exportul documentului combinat; build-ul și testele unitare CI au trecut în run `46595351074`; verificarea funcțională și pe dispozitiv rămâne necesară.
- [~] Împărțire PDF: împărțire în două fișiere la limita de după pagina curentă; adăugate teste unitare pentru intervalele de pagini și limite; CI în așteptare.
- [~] Teste unitare pentru împărțirea intervalelor și selecția imaginilor; încă lipsesc teste PDF end-to-end pe documente de probă pentru operațiile de pagină.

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
- **Status:** În lucru — funcțiile de organizare și instrumentele de imagini sunt implementate parțial; verificarea CI este necesară după ultimele modificări.
- **Ultima bază de cod:** commit `7669d594b7d23f4236b5ce301285bb15f4b9bce7` (teste pentru selectarea imaginii înlocuite).
- **Ultima verificare:** runul `46596789485` a trecut testele unitare și build-ul APK pentru versiunea cu inserare imagine, control de dimensiune și poziționare; înlocuirea imaginii și testele noi sunt încă în verificare CI. Testarea pe dispozitiv fizic nu a fost făcută.
- **Următorul pas:** verificarea CI pentru înlocuirea imaginii; apoi teste de integrare PDF și instrumente pentru adnotări profesionale.

## Jurnal de progres

- Registru inițial creat. Nicio funcție nouă din etapele 1–6 nu este declarată completă.

- Cerință UI: PDF-ul se deschide automat fullscreen; a fost adăugat buton hamburger în dreapta sus cu acțiuni pentru desen, evidențiere, undo, export și închiderea cititorului. Commit: `6c2a917d313123bb15f4ddcc7514dd87d7576366`. Validarea CI/dispozitiv este în așteptare.

- Etapa 1: adăugată comanda „Rotește pagina 90° și salvează copia”. Operația nu modifică PDF-ul original; produce un PDF nou și rotește numai pagina selectată. Commit: `ec7e73ffe1c86b2e8f8c25651b67c2496bc93fbf`. CI a trecut în run `46593435793` (teste unitare și build APK); testarea pe dispozitiv rămâne necesară.
- Etapa 1: adăugate comenzile de ștergere a paginii curente și mutare cu o poziție mai sus/jos. Fiecare creează o copie PDF și păstrează originalul. Commit: `1e3583fdcac58e5fa4ff8ee8cc49a3333fbc01d7`. Runul CI aferent a fost anulat automat înainte de teste.
- Etapa 1: adăugată extragerea paginii curente într-un PDF nou, fără modificarea documentului sursă. Commit: `8031087c50084560876ab41f1da52acc9510b1e1`. CI în curs la momentul actualizării.
- Etapa 1: adăugată îmbinarea a două sau mai multe PDF-uri selectate prin selectorul de documente Android; rezultatul este salvat ca fișier nou. Commit: `778f1feff20adebc1d07c4a8d581a89dadf6522f`. CI ulterior a trecut în run `46595351074` (teste unitare, build APK, upload artifact).
- Etapa 1: adăugată împărțirea PDF-ului în două documente: paginile de la început până la pagina curentă și paginile rămase; sunt cerute două locații de salvare, originalul rămâne nemodificat. Commit: `0316b4a6b39cbbe5abf17c085de00749b7f5eac2`.
- Teste: extrasă funcția pură `splitPageRanges` și adăugate teste pentru ordinea paginilor, împărțirea după prima/penultima pagină și respingerea limitelor invalide. Commit final teste: `862a585975461f6dec441eb37ea61c92b5a96b5c`. CI în așteptare.
- Etapa 1: adăugată inserarea unei imagini alese din selectorul Android pe pagina curentă; imaginea este centrată, păstrează proporțiile și PDF-ul original nu este modificat. Commit: `d07d0e52da13b21e58c59a2d74cc67a00e3f1501`. CI ulterior a trecut în runul `46596573309`.
- Etapa 1: adăugate setarea dimensiunii (10–80%) și repoziționarea orizontală/verticală a imaginii, cu teste unitare pentru proporții și limite de poziționare. Commituri: `fa50be751e9232b1b418bc4ac35a84e9ccb95a97`, `5d263b8593a07764cf142bc993b4a9029ea58c5e`, `ee10b4bf0b0189faa54a1ef52ffe5eb2a440e11e`, `acde0021447c8f6baa0a9064c0a4456af9af1a0f`, `9fe4924a57e73795681eb80b5ba22d5eebeba41b`. Runul `46596789485` a trecut build-ul/testele pentru această versiune.
- Etapa 1: adăugată înlocuirea unei imagini încorporate direct în resursele paginii, cu alegerea imaginii-țintă și salvare într-o copie nouă. Commit: `6acc54d75bc254013d8444cd5d8f36a70cacae6a`.
- Teste: adăugate verificări pentru indexul imaginii de înlocuit și limitele de selecție. Commit: `7669d594b7d23f4236b5ce301285bb15f4b9bce7`. CI în așteptare.
- Infrastructură: dezactivată anularea automată a rulărilor CI concurente (`cancel-in-progress: false`), deoarece commiturile succesive de cod și jurnal anulau testarea build-ului anterior. Commit: `522a240b8362e8515cb2e681fd649292055ab02d`.
