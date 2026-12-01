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
- [~] Cititor fullscreen edge-to-edge: eliminat antetul, bara inferioară, controalele de zoom și navigare permanentă; pagina PDF ocupă suprafața disponibilă, rămânând doar meniul plutitor din dreapta sus. Ascunderea barelor de sistem este activată pe durata cititorului și restaurată la ieșire. Comanda „Acasă” revine la Documentele mele fără ștergerea listei de fișiere recente. Prima rulare CI `46710668985` a identificat cod UI vechi rămas în layout (aliniere și structură); controalele persistente au fost eliminate în commiturile `53e69a738c737e6287bf486d03b689deaa9d87b7` și `9f13fd2de605a4933c5e874b534a169c71755d75` elimină controalele permanente și corectează încadrarea paginii în containerul fullscreen; CI run `46711855638` a eșuat din cauza unei acolade închise prematur, iar noua rulare pentru ultimul commit este în curs. Verificarea pe dispozitiv rămâne necesară.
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
- [~] Împărțire PDF: împărțire în două fișiere la limita de după pagina curentă; adăugate teste unitare pentru intervalele de pagini și limite; CI: primul test a eșuat din cauza unei interogări de test care cerea două cuvinte consecutive deși textul OCR conținea conjuncția «și»; testul a fost corectat să verifice termenul «stiinta» separat, în commit `6a7cd33ca63ab04cd66e37550ea20eacdab44385`; retestare CI în așteptare.
- [~] Teste unitare pentru împărțirea intervalelor și selecția imaginilor; încă lipsesc teste PDF end-to-end pe documente de probă pentru operațiile de pagină.

### 2. Adnotări profesionale și semnături desenate
- [~] Subliniere și tăiere cu linie: instrumente de trasare a unei linii drepte peste text; sublinierea este albastră, tăierea cu linie este roșie. Se exportă ca trasee vectoriale în PDF; CI a trecut în runul `46631714179`. Încă nu sunt adnotări PDF semantice de tip Underline/StrikeOut.
- [~] Notițe lipicioase: editor rapid din meniul fullscreen, text salvat per pagină și exportat ca adnotare PDF de tip Text; CI a trecut în runul `46631714179`. Casetele text libere rămân de implementat.
- [~] Ștampile PDF standard: adăugate în meniul fullscreen ștampilele Approved, Draft și Confidential; sunt salvate per pagină și exportate ca adnotări PDF Rubber Stamp. Codec-ul are teste unitare; CI a trecut în runul `46632503095`.
- [~] Semnătură desenată cu degetul/stylusul: zonă Canvas în dialog, desen în mai multe trasee, salvare per pagină și export în PDF ca imagine PNG. Teste codec pentru trasee separate și coordonate; CI pentru această implementare este în curs.
- [~] Semnătură tipărită: dialog pentru nume/semnătură, salvare persistentă per pagină și export ca imagine PNG încorporată în PDF, cu aspect cursiv. Teste codec pentru Unicode, coordonate și intrări invalide adăugate; CI run `46634298631` este în curs.
- [~] Salvare și export al adnotărilor: desene, evidențieri, ștampile, notițe, casete text și semnături sunt persistate per pagină și incluse la export; rămân teste end-to-end cu PDF-uri de probă și verificarea rezultatului în cititoare PDF externe. Previzualizare în pagină adăugată pentru semnături, casete text, ștampile și notițe; validarea CI este în curs.

### 3. OCR în limba română
- [~] OCR pentru documente scanate și fotografii: căutarea OCR ML Kit Latin exista deja; potrivirea căutării și extragerea fragmentului de rezultat ignoră diacriticele românești, iar fragmentul este selectat cu aceeași normalizare ca potrivirea. Teste unitare pentru fragmente cu diacritice, interogări fără diacritice, interogări goale și limitarea lungimii; testele unitare au trecut în run `46645461685`; testul instrumentat de export PDF rulează pe emulator.
- [~] Suport pentru limba română și diacritice: normalizare Unicode NFD pentru ă/â/î/ș/ț atât în textul PDF, cât și în rezultatele OCR; normalizarea ignoră și punctuația dintre cuvinte. Teste unitare pentru diacritice, punctuație și potrivire negativă. Mai trebuie testat cu scanări românești reale.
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
- [~] Pictogramă Android adaptivă adăugată: document alb cu accente cyan/turcoaz și marcaj PDF coral, fundal albastru-petrol; resurse VectorDrawable + adaptive icon și înregistrare în AndroidManifest. MinSdk 26 permite folosirea directă a adaptive icon. Build-ul CI pentru integrare este în așteptare; previzualizarea pe launcher/dispozitiv rămâne de verificat.
- [~] La deschiderea unui PDF, documentul intră automat în modul fullscreen.
- [~] Meniu cu pictograma hamburger (trei linii) în colțul din dreapta sus, cu acces la instrumentele cititorului.
- [ ] Verificare CI și testare pe dispozitiv pentru fluxul fullscreen și meniu.

## Stare curentă

- **Etapa activă:** Etapele 1, 2 și 3 — editare/organizare PDF, adnotări și căutare OCR în română.
- **Status:** În lucru — funcțiile de adnotare sunt implementate și trec CI pe etape individuale. Previzualizarea semnăturilor a trecut CI în run `46636006903`; previzualizarea casetelor text, ștampilelor și notițelor a fost adăugată în commit `76e412abcf6fd48769435320524857fc405387fb`; prima rulare CI `46640252692` a identificat două erori de compilare (import `widthIn` lipsă și separator de linie introdus literal). Am corectat ambele în commit `38704cbb66fee716d08fc36681aecb2ebf38c30b`; CI run `46641316399` a confirmat că separatorul de linie literal persista; acesta a fost înlocuit direct prin separarea apelurilor în commit `1801345cb1bcda88190194fb5998654b93c4fde3`; CI run `46641578037` a trecut integral testele unitare, `assembleDebug` și upload-ul APK pentru commitul `dc7a050003b4e3fe4ab2b0021c8acb287ba875ca`; acesta include corecția sintaxei din commitul `1801345cb1bcda88190194fb5998654b93c4fde3`.
- **Ultima bază de cod:** commit `9f13fd2de605a4933c5e874b534a169c71755d75` (corecție structură container fullscreen; pagina PDF rămâne în același Box cu meniul plutitor).
- **Ultima verificare:** runul `46641578037` a trecut testele unitare, build-ul `assembleDebug` și upload-ul APK după corecția previzualizării adnotărilor; runul `46645461685` a trecut testele unitare, dar emulatorul CI nu a pornit (ADB: connection refused pe portul 5554), deci testul instrumentat nu a fost executat; runul `46636006903` a validat previzualizarea semnăturii; runul `46635347274` a validat semnătura desenată. Runul `46634298631` a validat semnătura tipărită. Runul `46633624355` a validat casetele text Unicode. Runul `46633302185` a validat prima versiune a casetelor text; runul `46632789246` a validat ștampilele PDF; runul `46631714179` a validat notițele lipicioase. Nu există testare pe dispozitiv fizic.
- **Următorul pas:** confirmarea CI pentru commitul `9f13fd2de605a4933c5e874b534a169c71755d75`; dacă trece, continuă verificarea gesturilor și a fluxurilor de editare, apoi testarea pe dispozitiv a afișării fără bare de sistem, a meniului plutitor și a revenirii Acasă.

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
- Etapa 3: normalizare Unicode NFD a căutării, astfel încât termenii românești fără diacritice să găsească textul cu diacritice și invers, atât în PDF-urile cu text, cât și în rezultatele OCR. Teste unitare pentru ă/â/î/ș/ț și căutări invalide. Commituri: `e125078a3f717ff7595ebe4b481515f298a847e6`, `c341aa6c1400247334d641f480237f2c9330224b`. CI în așteptare.
- Infrastructură: dezactivată anularea automată a rulărilor CI concurente (`cancel-in-progress: false`), deoarece commiturile succesive de cod și jurnal anulau testarea build-ului anterior. Commit: `522a240b8362e8515cb2e681fd649292055ab02d`.

- Corecție CI: testul de căutare românească a arătat că virgula dintre cuvinte împiedica potrivirea expresiei fără punctuație. Normalizarea elimină acum semnele de punctuație și compactează spațiile, pe lângă diacritice. Commit: `ae4bb65ec48edc3dc64c483bfcd6e16557c1f3b7`. CI run `46598890049` a trecut (teste unitare și build APK).

- Etapa 2: adăugate instrumente de subliniere și tăiere cu linie în meniul fullscreen. Utilizatorul trasează o linie dreaptă peste zona de text; liniile sunt salvate împreună cu celelalte desene și exportate vectorial în PDF. Commit: `d500e8b55fc787ab265f0cba157f3a4c27d3405b`. CI run `46599328289` este în așteptare; runul precedent pentru actualizarea roadmap-ului `46599201223` rulează.

- Corecție build: CI a identificat un al doilea apel `PdfDrawingOverlay` din modul standard fără noul parametru `straightLine`. Apelul a fost actualizat; commit `b4cb13a6b0aae6e98cd5860da2cbe3a6f6d3e8b0`, CI run `46631516414` a trecut testele unitare, build-ul APK și upload-ul artifact.
- Etapa 2: adăugat editorul de notițe lipicioase în meniul fullscreen. Notița este salvată pentru pagina curentă și reutilizează exportul existent ca adnotare PDF de tip Text. Commit `8dc829aaa3a6018f2f066396371a96ca1493cc32`; CI run `46631714179` a trecut testele unitare, build-ul APK și upload-ul artifact.

- Etapa 2: adăugate ștampile PDF standard Approved, Draft și Confidential. Se memorează separat pentru fiecare pagină și se exportă ca adnotări Rubber Stamp. Adăugate teste unitare pentru codec și filtrarea numelor suportate. Un prim CI a identificat numele greșit al clasei PDFBox (`PDAnnotationStamp`); corectat la `PDAnnotationRubberStamp`. Commit corectat `928290a023cedaeed48b70c6d10dae691917eee2`; CI run `46632503095` a trecut testele unitare, build-ul APK și upload-ul artifact.

- Etapa 2: casete text adăugate din meniul fullscreen; textul este memorat per pagină, acceptă caractere Unicode românești și se exportă într-un PNG încorporat în PDF. Un prim CI a arătat că build-ul PDFBox Android folosit nu include `PDAnnotationFreeText`; implementarea a fost schimbată la randare raster cu Android `StaticLayout` și inserare imagine PDFBox. Dimensiunea este scalată pentru a încăpea în pagină. Teste unitare pentru codec (inclusiv text Unicode, delimitatori și coordonate invalide). Commit final `d4232b9f0c3be2caf3c79c758ff3d908a4f5649c`; CI run `46633624355` a trecut testele, build-ul APK și upload-ul artifact. Limitare: textul casetei este rasterizat și nu rămâne selectabil/căutabil.

- Etapa 2: adăugată semnătură tipărită prin dialog (nume sau text de semnătură), memorare separată per pagină și export în PDF ca imagine PNG cu font cursiv. Limită: aceasta este o semnătură vizuală, nu o semnătură digitală bazată pe certificat și nu dovedește identitatea semnatarului. Teste unitare pentru codec, caractere Unicode, coordonate și intrări invalide. Commit implementare `6df7b2fec92a7e43ba313a4fab65edb5d7a6aeb0`; commit teste `b20e7a634d0d3125e23eddcebd5c140f456eeb4f`; CI run `46634298631` a trecut testele unitare, build-ul APK și upload-ul artifact.

- Etapa 2: extins dialogul semnăturii pentru desen direct cu degetul sau stylusul. Traseele multiple sunt păstrate distinct (fără linii de legătură între ridicările stylusului), memorate per pagină și rasterizate în PDF la export. Teste unitare pentru persistența traseelor, separarea liniilor, coordonate și intrări invalide. Commituri: `c6045dc44896f58f0079a1a78ccdbe6292fa26bf`, `2974aa9ba5d99a6894c4af72106d3a76ca65af34`, teste `4b9613d49e861ed72ff8526cb383bdf15379a6a4`. Primele rulări CI au identificat o referință Compose `StrokeCap` necalificată; corectată prin referința completă și stabilizarea `pointerInput`. CI run `46635347274` a trecut testele, build-ul APK și upload-ul artifact.

- Validare semnătură desenată: CI run `46635347274` a trecut integral testele unitare, `assembleDebug` și upload-ul APK după corecția referinței `StrokeCap` și a cheii stabile `pointerInput`. Commit final validat: `a1bf660da6e61fb940d0488845411c7200ba6b63`. Funcția rămâne în lucru până la verificarea exportului pe PDF-uri reale și testarea pe dispozitiv.

- Etapa 2: adăugată previzualizarea semnăturilor salvate direct peste pagina PDF, în modul standard și fullscreen. Previzualizarea redă traseele desenate separat și textul în font cursiv; poziția este derivată din coordonatele normalizate salvate. Commit `972d217f43f35fd34a3349b474ad296aec7e117a`; CI run `46636006903` a trecut testele unitare, build-ul APK și upload-ul artifact. Testarea vizuală pe dispozitiv și verificarea exportului în cititoare PDF externe rămân necesare.

- Validare previzualizare semnătură: CI run `46636006903` a trecut integral testele unitare, `assembleDebug` și upload-ul APK. Commit validat `972d217f43f35fd34a3349b474ad296aec7e117a`. Verificarea vizuală pe dispozitiv și potrivirea exactă a poziției în PDF exportat rămân de făcut.

- Etapa 2: adăugată previzualizarea în pagină pentru casete text, ștampile Approved/Draft/Confidential și notițe lipicioase, atât în cititorul standard, cât și fullscreen. Pozițiile casetelor text urmează coordonatele normalizate folosite la export; ștampilele și notițele au reprezentări vizuale pe pagină. Commit `76e412abcf6fd48769435320524857fc405387fb`; erorile de compilare identificate în CI au fost corectate în commit `38704cbb66fee716d08fc36681aecb2ebf38c30b`; CI run `46641316399` a identificat aceeași eroare de sintaxă; corectată în commit `1801345cb1bcda88190194fb5998654b93c4fde3`, validarea CI `46641551749` este în așteptare. Previzualizarea nu înlocuiește verificarea PDF-ului exportat într-un cititor extern.

- Validare previzualizare adnotări: CI run `46641578037` a trecut testele unitare, `assembleDebug` și upload-ul APK pentru commitul `dc7a050003b4e3fe4ab2b0021c8acb287ba875ca`. Eroarea de sintaxă a fost eliminată; verificarea vizuală și exportul în cititoare PDF externe rămân necesare.

- Testare end-to-end export PDF: expusă funcția de export pentru testare instrumentată, adăugată configurarea AndroidJUnitRunner și un test care exportă notiță, evidențiere, ștampilă, casetă text, semnătură tipărită/desenată și desen vectorial, apoi redeschide documentul și verifică tipurile de adnotări și imaginile încorporate; testul verifică și că sursa nu este modificată. CI extins să ruleze testul pe emulator Android API 35. Commituri: `9cc0033722224f40aa29d85d5f1cdaf077d5b805`, `d31c8ee1a984ac08caadf4cadfce207a47b1f8b6`, `674aebfc6f7fc53e6e06650db3ce1c9b0acfc17e`, `26f7e4d75d0e805127d90215156eb5b8b835cb62`.

- OCR română: fragmentul afișat pentru rezultatele OCR folosește acum aceeași potrivire normalizată ca motorul de căutare; interogări fără diacritice găsesc linia OCR cu diacritice, iar lungimea fragmentului este limitată. Adăugate teste unitare pentru potrivire și trunchiere. Commituri: `103be57b3687d19da25cf6eba856b5e94158983d`, `115a8d94f8d4ffc000dca2d69b904edb017f853f`, `81d49ba3742a6a8e729a681b634afe5028885724`.

- Diagnostic CI OCR: testul `ocrSnippetFindsRomanianLineWithoutDiacriticsInQuery` a eșuat deoarece aștepta ca expresia «stiinta invatamant» să fie un subșir continuu al liniei «Știință și învățământ»; normalizarea diacriticelor nu elimină conjuncția «și». Testul a fost corectat să verifice termenul «stiinta» și rulat din nou în CI. Nu s-a schimbat comportamentul de căutare în aplicație.

- CI `46645461685`: testele unitare au trecut după corectarea testului OCR; testul instrumentat de export PDF rulează încă pe emulator Android API 35. Build-ul APK și publicarea artefactului sunt în așteptare.


- Test export PDF: CI run `46645461685` a trecut testele unitare, dar nu a reușit să pornească emulatorul Android (ADB a raportat `Connection refused` pe portul 5554); nu este o eșuare a aserțiunilor testului. Testul a fost întărit pentru compatibilitate PDFBox Android: fișierele PDF sunt acum încărcate prin `InputStream`, nu prin suprasarcina `PDDocument.load(File)`. Commit: `b6156c0c348cfdda879bf704892589783d9d4715`. Rulare CI nouă necesară pentru compilarea testului instrumentat și reluarea emulatorului.


- Interfață și gesturi: verificarea statică a `MainActivity.kt` a identificat detectoare pointer separate pentru swipe și pinch în zona fullscreen, ceea ce putea produce competiție la consumarea evenimentelor tactile. Înlocuite cu `detectTransformGestures`: la zoom 100%, deplasarea orizontală suficientă schimbă pagina; gestul multi-touch modifică nivelul de zoom; swipe-ul este dezactivat cât timp desenul/evidențierea sunt active. Pragul este adaptiv (maxim dintre 42 dp și 9% din lățimea zonei). Commit `0840aca7d1b1afd70c80e07991da90be431972de`; CI run `46650895323` este în așteptare. Aceasta este o corecție de cod, nu o validare pe telefon.

- Interfață principală: ecranul fără document deschis a fost reorganizat după captura de referință: titlu „Documentele mele”, carduri rapide pentru deschidere PDF/îmbinare/semnare/unelte, secțiune de fișiere recente cu reluarea ultimului document și buton de răsfoire. Cardurile folosesc acțiuni reale; opțiunea de semnare este dezactivată până la deschiderea unui PDF. Commit `412cf0d5dcffb1a9296b996903a8d6511099ddfa`; dimensiunile cardurilor au fost corectate în `fa750af2b9d6804a539d04d478d8a11d71e23c18`. CI run `46653051200` este în așteptare. Aspectul ecranului de citire va fi rafinat separat după a doua captură.

- Cititor fullscreen: bara inferioară a fost înlocuită cu un dock compact cu cinci instrumente (Evidențiază, Desen, Text, Semnează, Mai mult), inspirat de captura de referință. Primele două comută instrumentele tactile existente; Text și Semnează deschid dialogurile existente; Mai mult deschide meniul complet. Am adăugat și `PdfAnnotationPreview` în zona paginii pentru casete text, ștampile și notițe, alături de previzualizarea semnăturilor. Commit de implementare `e33ee89ba3a31ca47412919f4545938a5becec55`; corecție de layout `71aa5ce90723ac2292e6e087d68d72c74da45e99`. CI run `46654065253` este în așteptare. Nu s-a efectuat test fizic pe telefon.

- CI pentru redesign: run `46654115979` a eșuat la compilarea Kotlin din cauza importului lipsă `androidx.compose.ui.draw.clip` (linia 2907), nu din cauza testelor logice. Importul a fost adăugat în commit `245ba04ef5709754338c3bb3e322e6bc901ad824`; verificarea noului commit este în curs.


- Infrastructură CI: testul instrumentat de export PDF a fost mutat într-un job separat, cu `continue-on-error`, astfel încât pornirea instabilă a emulatorului să nu blocheze testele unitare, compilarea și publicarea APK-ului. Au fost adăugate opțiuni headless pentru emulator (`-no-window`, `swiftshader`, fără audio/boot animation) și dezactivarea animațiilor. Commit: `6882cf0595af1aacfbff8345e4840202e50456da`. Jobul emulatorului rămâne vizibil ca rezultat separat și trebuie să treacă înainte de a considera exportul PDF validat.

- Cerință nouă de design: pictograma oficială PDF Freedom trebuie inclusă în livrare, în stil Liquid Glass turcoaz/cyan/alb, cu variante adaptive Android și legacy. Nu este bifată ca terminată până la integrarea resurselor și verificarea build-ului/afișării. 
- Pictogramă Android: create resursele `ic_launcher_foreground.xml`, `mipmap-anydpi-v26/ic_launcher.xml` și culoarea de fundal `ic_launcher_background`; înregistrată ca `android:icon` și `android:roundIcon` în manifest. Commituri: `1ca4710498f0447d5ec5f2a0dd441ba77d6f2070`, `705a8a5ad639d0717c9a32d296b7564d3b5d8621`, `bead28f9c393d5c337e4540bce9566cc0da13e92`, `0f5470ea4745f60fd01ff2a16be56ac2f77168e2`. CI run `46709582570` a fost pornit pentru manifest; verificarea build-ului și a resurselor este în așteptare.

- Corecție cititor fullscreen: prima verificare a commitului `145901cb6256ed1007d64defde62e4470620f7db` a eșuat la compilare din cauza controalelor vechi de zoom/navigare rămase în layout după trecerea la Box edge-to-edge. Am eliminat bara de instrumente, zoom-ul și navigarea permanente, astfel încât pagina să ocupe ecranul și să rămână doar meniul plutitor. Commit `53e69a738c737e6287bf486d03b689deaa9d87b7`; CI run `46711855638` în curs.

- Corecție structură fullscreen: verificarea CI `46711855638` a arătat că o acoladă închidea containerul principal înaintea paginii PDF, scoțând pagina din Box-ul care gestionează alinierea. A fost eliminată închiderea prematură, iar pagina și meniul plutitor sunt acum copii ai aceluiași container fullscreen. Commit `9f13fd2de605a4933c5e874b534a169c71755d75`; CI nou în curs.
