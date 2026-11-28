# Implementatieplan: jaarlijkse awards

Status: fasen 1–5 geïmplementeerd; fase 6 lokaal afgerond, productie-uitrol open

Laatste inhoudelijke update: 28 november 2026

Dit document is bedoeld als leidraad en overdracht voor de implementatie van jaarlijkse awards. Het legt de gekozen eenvoudige richting vast, zodat tijdens de implementatie niet opnieuw fundamentele product- en datamodelkeuzes hoeven te worden gemaakt.

## 1. Doel en scope

Vlasje24 moet per kalenderjaar awards kunnen tonen, bijvoorbeeld:

- beste nummer;
- beste artiest;
- beste nieuwkomer;
- beste lyrics;
- beste melodie.

De lijst met awards staat niet vast. Een award kan in een bepaald jaar worden toegevoegd of juist niet worden uitgereikt. Sommige awards hebben alleen een winnaar; andere awards hebben een top 3.

Alle uitslagen worden handmatig door een admin ingevoerd. Ook objectief te bepalen awards, zoals beste nummer op basis van punten, worden niet automatisch door de applicatie berekend of bijgewerkt.

De eerste versie omvat:

- awards per kalenderjaar;
- awards voor nummers of artiesten;
- precies één winnaar of een top 3;
- handmatig aanmaken, bewerken en verwijderen door een admin;
- directe publieke zichtbaarheid na opslaan;
- een publieke awardpagina met jaarkeuze.

Niet in de eerste versie:

- automatische berekening van winnaars;
- onderscheid tussen objectieve en subjectieve awards in de database;
- concepten, publicatiemomenten of een publicatieworkflow;
- een centrale catalogus met awardcategorieën;
- nominaties;
- publieksstemmen;
- gedeelde plaatsen of ex aequo-resultaten;
- vrije tekst als winnaar;
- toelichtingen, juryteksten of opgeslagen puntentotalen;
- awardbadges op nummer- en artiestdetailpagina's;
- handmatig herschikken van awards.

## 2. Reeds gemaakte keuzes

| Onderwerp | Keuze | Reden |
|---|---|---|
| Vastleggen uitslagen | Alles handmatig opslaan | Eenvoudig en voorspelbaar; geen berekeningslogica of snapshots nodig |
| Zichtbaarheid | Direct zichtbaar na opslaan | Geen status- of publicatiemodel nodig |
| Jaarindeling | Kalenderjaar als integer | Sluit aan op de bestaande jaarfilters van charts en statistieken |
| Ontvanger | Per award `SONG` of `ARTIST` | Awards horen in de huidige scope altijd bij een bestaand nummer of bestaande artiest |
| Aantal resultaten | Precies één of drie | Ondersteunt top 1 en top 3 zonder generiek ranglijstmodel |
| Plaatsbepaling | Volgorde van ingevoerde ontvangers | Het eerste ID is plaats 1, enzovoort |
| Awardcategorieën | Geen aparte catalogus | Naam en aanwezigheid mogen per jaar vrij verschillen |
| Volgorde awards | Volgorde van aanmaken (`award_id`) | Geen extra sorteerveld of beheerinterface nodig |
| Database | Twee tabellen: `award` en `award_result` | Voorkomt herhaling van awardgegevens bij een top 3 |
| Schemawijzigingen | Alleen via een nieuwe Flyway-migratie | Sluit aan op de bestaande projectafspraken |

Het aantal plaatsen wordt niet apart in `award` opgeslagen. Eén resultaat betekent een top 1 en drie resultaten betekenen een top 3. Award en resultaten worden altijd samen in één transactie opgeslagen, waardoor geen half ingevulde top 3 publiek zichtbaar kan worden.

## 3. Huidige projecttoestand

### Relevante bestaande functionaliteit

- De backend gebruikt Java 21, Spring Boot, JPA/Hibernate, MySQL en Flyway.
- De frontend gebruikt React, TypeScript, React Router en TanStack Query.
- Nummers en artiesten hebben bestaande publieke DTO's en detailpagina's.
- `GET /api/v1/search?q=...` zoekt al in nummers en artiesten en kan in het adminformulier worden hergebruikt.
- Alle publieke `GET /api/**`-requests zijn toegestaan.
- Alle routes onder `/api/v1/admin/**` vereisen al `ROLE_ADMIN`.
- Muterende frontendrequests gebruiken al sessiecookies en CSRF via de centrale API-client.
- Het adminscherm is opgebouwd uit tabbladen en kan met een tab `Awards` worden uitgebreid.
- De huidige laatste Flyway-migratie is `V8__add_chart_notification_preference.sql`.

### Relevante bestanden

- `backend/src/main/resources/db/migration/`
- `backend/src/main/java/nl/vlasje24/domain/Song.java`
- `backend/src/main/java/nl/vlasje24/domain/Artist.java`
- `backend/src/main/java/nl/vlasje24/service/SongService.java`
- `backend/src/main/java/nl/vlasje24/service/SearchService.java`
- `backend/src/main/java/nl/vlasje24/controller/AdminController.java`
- `backend/src/main/java/nl/vlasje24/config/SecurityConfig.java`
- `frontend/src/types/api.ts`
- `frontend/src/api/client.ts`
- `frontend/src/App.tsx`
- `frontend/src/components/layout/AppShell.tsx`
- `frontend/src/pages/AdminPage.tsx`

## 4. Doelarchitectuur

```text
Adminformulier
  │
  ├─ naam, jaar en ontvangerstype
  ├─ één of drie gekozen ontvangers
  │
  └─ POST/PATCH ─► AwardService ─► award + award_result (één transactie)
                                           │
                                           ▼
Publieke awardpagina ◄─ GET /awards/{year} ┘
```

Er is geen aparte publicatiestap. Zodra de transacties voor `award` en `award_result` zijn gecommit, levert het publieke endpoint de nieuwe of gewijzigde award terug.

## 5. Datamodel

Voeg bij implementatie een nieuwe Flyway-migratie toe. Op basis van de huidige migraties wordt dit naar verwachting:

```text
V9__create_awards.sql
```

Controleer vóór implementatie opnieuw welke migratieversies werkelijk bestaan. Een al gebruikt versienummer mag nooit worden hergebruikt en bestaande migraties worden niet gewijzigd.

### `award`

| Kolom | Type/richting | Opmerking |
|---|---|---|
| `award_id` | `INT` auto increment, PK | Technische sleutel en impliciete weergavevolgorde |
| `award_year` | `INT` not null | Kalenderjaar, applicatie valideert 1900–2100 |
| `name` | `VARCHAR(100)` not null | Getoonde awardnaam |
| `recipient_type` | `VARCHAR(10)` not null | Alleen `SONG` of `ARTIST` |

Constraints en indexen:

- unique constraint op `(award_year, name)`;
- check constraint voor `recipient_type IN ('SONG', 'ARTIST')`;
- index op `award_year` voor jaaroverzichten.

De naam wordt bij invoer getrimd. De standaard MySQL-collatie bepaalt of de unique constraint hoofdletterongevoelig is; controleer dit in de migratietest.

### `award_result`

| Kolom | Type/richting | Opmerking |
|---|---|---|
| `award_result_id` | `INT` auto increment, PK | Eenvoudige JPA-identiteit |
| `award_id` | `INT` not null, FK | Verwijst naar `award` |
| `place` | `TINYINT` not null | Plaats 1, 2 of 3 |
| `song_id` | nullable `INT`, FK | Gevuld bij een nummeraward |
| `artist_id` | nullable `INT`, FK | Gevuld bij een artiestaward |

Constraints en foreign-keygedrag:

- check constraint voor `place IN (1, 2, 3)`;
- check constraint die afdwingt dat precies één van `song_id` en `artist_id` gevuld is;
- unique constraint op `(award_id, place)`;
- unique constraint op `(award_id, song_id)`;
- unique constraint op `(award_id, artist_id)`;
- verwijderen van een award verwijdert de bijbehorende resultaten via `ON DELETE CASCADE`;
- verwijderen van een gekoppeld nummer of gekoppelde artiest wordt via de foreign key geblokkeerd.

De database kan zonder triggers niet eenvoudig afdwingen dat `recipient_type = 'SONG'` overeenkomt met een gevuld `song_id`. Deze domeinregel wordt daarom in `AwardService` gevalideerd en met servicetests afgedekt. De database garandeert wel dat nooit beide doelkolommen tegelijk gevuld of leeg zijn.

### JPA-model

Voeg toe:

```text
domain/Award.java
domain/AwardResult.java
domain/AwardRecipientType.java
repository/AwardRepository.java
repository/AwardResultRepository.java
```

Richting van de relaties:

- `Award` heeft een `List<AwardResult>`;
- gebruik `CascadeType.ALL` en `orphanRemoval = true`;
- sorteer resultaten met `@OrderBy("place ASC")`;
- `AwardResult` heeft een verplichte relatie naar `Award`;
- `AwardResult` heeft een optionele relatie naar `Song` en een optionele relatie naar `Artist`;
- voeg geen awards-collecties toe aan `Song` of `Artist`, omdat die voor deze feature niet nodig zijn.

## 6. API-ontwerp

Alle routes blijven onder `/api/v1`.

### Publieke endpoints

| Methode | Endpoint | Toegang | Gedrag |
|---|---|---|---|
| `GET` | `/awards/years` | Publiek | Geeft jaren met minstens één award terug, nieuwste eerst |
| `GET` | `/awards/{year}` | Publiek | Geeft alle awards van het jaar terug, op `award_id`, met resultaten op plaats |

Voorgestelde jaarrespons:

```json
{
  "year": 2026,
  "awards": [
    {
      "awardId": 1,
      "name": "Beste lyrics",
      "recipientType": "SONG",
      "results": [
        {
          "place": 1,
          "song": {
            "songId": 42,
            "title": "Voorbeeld",
            "imageUrl": null,
            "previewUrl": null,
            "artists": []
          },
          "artist": null
        }
      ]
    }
  ]
}
```

Bij een artiestresultaat is `artist` gevuld en `song` `null`. De bestaande `SongDto` en `ArtistDto` worden hergebruikt, zodat links, afbeeldingen en artiestnamen consistent blijven met de rest van de website.

Een geldig jaar zonder awards retourneert `200 OK` met een lege `awards`-lijst. Een syntactisch ongeldig jaar retourneert `400 Bad Request`.

### Adminendpoints

| Methode | Endpoint | Toegang | Gedrag |
|---|---|---|---|
| `POST` | `/admin/awards` | ADMIN + CSRF | Maakt award en alle resultaten atomair aan |
| `PATCH` | `/admin/awards/{awardId}` | ADMIN + CSRF | Vervangt de bewerkbare awardgegevens en alle resultaten |
| `DELETE` | `/admin/awards/{awardId}` | ADMIN + CSRF | Verwijdert award en resultaten; retourneert 204 |

Create en update gebruiken hetzelfde volledige requestmodel:

```json
{
  "year": 2026,
  "name": "Beste lyrics",
  "recipientType": "SONG",
  "recipientIds": [42, 17, 81]
}
```

De volgorde van `recipientIds` bepaalt de plaats. In dit voorbeeld is nummer 42 eerste, nummer 17 tweede en nummer 81 derde.

Voorgestelde DTO's:

```text
SaveAwardDto
AwardResultDto
AwardDto
AwardsYearDto
```

`POST` retourneert bij voorkeur de aangemaakte `AwardDto` met status 201. `PATCH` retourneert de bijgewerkte `AwardDto`. Daardoor kan de frontend direct de serverrepresentatie gebruiken. De bestaande `CreatedDto` hoeft dan niet voor awards te worden gebruikt.

### Foutsemantiek

- `400`: ongeldige invoer, waaronder twee ontvangers, lege naam of dubbele ontvanger-ID's;
- `401`: niet ingelogd;
- `403`: geen adminrol of ontbrekende/ongeldige CSRF-token;
- `404`: award, nummer of artiest bestaat niet;
- `409`: er bestaat al een award met dezelfde naam in hetzelfde jaar.

Voeg voor het conflict een kleine award-specifieke exception en handler toe, zodat de unique constraint niet als generieke 500-fout naar buiten komt. Databaseconstraints blijven de laatste verdedigingslaag tegen gelijktijdige dubbele requests.

## 7. Backendimplementatie

### `AwardRepository`

Benodigde queries/methoden:

- awards voor een jaar, gesorteerd op `awardId`;
- distinct awardjaren, aflopend;
- controle op bestaande naam binnen een jaar, met uitsluiting van het huidige ID bij bewerken.

Houd de querystrategie in de eerste versie eenvoudig. Het verwachte aantal awards per jaar is klein. Voorkom alleen dat song-artiesten buiten een actieve read-only transactie worden benaderd; gebruik waar nodig de bestaande `SongService.toSongDto` binnen `AwardService`.

### `AwardService`

Maak één featuregerichte service voor publieke reads en adminmutaties. Verantwoordelijkheden:

1. naam trimmen;
2. jaar en ontvangerlijst valideren;
3. precies één of drie unieke ontvangers vereisen;
4. dubbele awardnaam binnen hetzelfde jaar weigeren;
5. alle opgegeven nummers of artiesten opzoeken;
6. resultaten in requestvolgorde aanmaken met plaats 1–3;
7. create/update/delete transactioneel uitvoeren;
8. entiteiten naar publieke DTO's omzetten;
9. awardjaren en jaaroverzichten ophalen.

Bij een wijziging van `recipientType` worden de oude resultaten volledig verwijderd en vervangen door nieuwe resultaten. Een gedeeltelijke patch van losse plaatsen is bewust niet nodig.

### Controllers

Voeg een publieke `AwardController` toe onder `/api/v1/awards`.

Voeg de drie beheermethoden toe aan de bestaande `AdminController`, of maak alleen als die controller tijdens implementatie onoverzichtelijk wordt een kleine `AdminAwardController` onder dezelfde `/api/v1/admin/awards`-route. De routebeveiliging werkt in beide gevallen via de bestaande wildcard in `SecurityConfig`.

Er is normaal geen wijziging nodig in `SecurityConfig` of CORS:

- publieke GET-routes zijn al toegestaan;
- adminroutes zijn al beschermd;
- `POST`, `PATCH` en `DELETE` staan al in de CORS-configuratie;
- de frontend-API-client verzorgt al CSRF.

## 8. Publieke frontend

### Typen en API-client

Voeg in `frontend/src/types/api.ts` toe:

```text
AwardRecipientType = 'SONG' | 'ARTIST'
AwardResultDto
AwardDto
AwardsYearDto
SaveAwardRequest
```

Voeg in `frontend/src/api/client.ts` toe:

```text
getAwardYears()
getAwards(year)
createAward(data)
updateAward(awardId, data)
deleteAward(awardId)
```

Gebruik uitsluitend relatieve `/api/v1`-paden en de bestaande `get`- en `mutate`-helpers.

### Pagina en routes

Maak:

```text
frontend/src/pages/AwardsPage.tsx
```

Voeg routes toe:

```text
/awards
/awards/:year
```

Gedrag:

1. `/awards` haalt de beschikbare jaren op en kiest het nieuwste jaar;
2. als er nog geen awardjaren bestaan, toont de pagina een lege toestand;
3. `/awards/:year` toont het gekozen jaar en houdt de jaarkeuze deelbaar via de URL;
4. de jaarkeuze navigeert naar de corresponderende jaarroute;
5. een onbekend maar geldig jaar toont een leeg overzicht en geen algemene foutpagina.

Voeg in `AppShell` een navigatielink `Awards` toe. Controleer daarbij expliciet de mobiele header, omdat daar naast de bestaande links ook de zoekknop staat.

### Weergave

Toon per award een kaart met:

- awardnaam;
- plaatsnummer bij een top 3;
- nummerafbeelding, titel en artiestnamen bij `SONG`;
- artiestnaam bij `ARTIST`;
- links naar de bestaande nummer- of artiestdetailpagina.

Een award met één resultaat hoeft geen nadrukkelijk nummer `1` te tonen; een winnaarlabel is voldoende. Een top 3 toont duidelijk plaatsen 1, 2 en 3.

Benodigde states:

- laden;
- fout bij ophalen;
- nog geen awardjaren;
- gekozen jaar zonder awards;
- normaal overzicht.

## 9. Adminfrontend

Maak:

```text
frontend/src/components/admin/AwardManagement.tsx
```

Voeg in `AdminPage` een tab `Awards` toe.

### Formulier

Het formulier bevat:

- jaar;
- naam;
- ontvangerstype `Nummer` of `Artiest`;
- formaat `Top 1` of `Top 3` als UI-keuze;
- zoekveld voor nummers of artiesten;
- één of drie geordende selecties;
- opslaan en annuleren bij bewerken.

De keuze top 1/top 3 is alleen frontendstate. De backend ontvangt uitsluitend de uiteindelijke lijst `recipientIds` en leidt het formaat af uit de lijstlengte.

Hergebruik `api.search(query)` voor het zoeken. Toon bij een nummer de titel en artiestnamen; toon bij een artiest de naam. Filter de zoekresultaten op het gekozen `recipientType`. Zoek vanaf minimaal twee tekens en debounce vergelijkbaar met de bestaande `SearchBar`.

Bij wisselen van ontvangerstype worden bestaande selecties gewist, zodat een nummer niet per ongeluk als artiest-ID wordt verstuurd. Dezelfde ontvanger kan niet op meerdere plaatsen worden geselecteerd.

### Beheer bestaand jaar

Toon onder het formulier de reeds opgeslagen awards van het gekozen jaar, met:

- naam en ontvangerstype;
- winnaar of top 3;
- knop `Bewerken`;
- knop `Verwijderen` met bevestiging.

Bij bewerken wordt het formulier met de bestaande waarden gevuld. `PATCH` vervangt de volledige award en resultaten. Na create, update of delete worden minimaal deze TanStack Query-caches geïnvalideerd:

- lijst met awardjaren;
- awards van het oude jaar;
- awards van het nieuwe jaar, wanneer het jaar bij bewerken is gewijzigd.

Hierdoor is iedere wijziging direct zichtbaar op de publieke pagina.

## 10. Validatie en domeinregels

Valideer server-side, ook wanneer de frontend dezelfde controles uitvoert:

- `year`: 1900–2100;
- `name`: na trim niet leeg, maximaal 100 tekens;
- `recipientType`: verplicht en bekend enumlid;
- `recipientIds`: verplicht, precies 1 of 3 elementen;
- alle ID's: positief en onderling uniek;
- alle gekoppelde records bestaan;
- gekozen entiteiten passen bij het ontvangerstype;
- naam is uniek binnen het jaar.

De regel “precies één of drie” kan eenvoudig in `AwardService` worden gecontroleerd. Een custom Bean Validation-annotatie is voor deze kleine feature niet nodig.

Gebruik `NotFoundException` voor ontbrekende awards en ontvangers. Voeg alleen een nieuwe exception toe voor het naamconflict als dat nodig is om een duidelijke 409-respons te geven.

## 11. Tests

### Backendservicetests

Test minimaal:

- award met één nummer wordt met plaats 1 opgeslagen;
- top 3 artiesten wordt in requestvolgorde als plaats 1–3 opgeslagen;
- twee ontvangers worden geweigerd;
- nul of meer dan drie ontvangers worden geweigerd;
- dubbele ontvanger-ID's worden geweigerd;
- onbekend nummer of onbekende artiest geeft 404;
- dubbele awardnaam in hetzelfde jaar geeft conflict;
- dezelfde naam in een ander jaar is toegestaan;
- update vervangt oude resultaten volledig;
- wijziging van nummeraward naar artiestaward werkt en laat geen oude resultaten staan;
- verwijderen verwijdert de award;
- jaaroverzicht sorteert awards op `awardId` en resultaten op plaats;
- beschikbare jaren worden aflopend teruggegeven.

### Controllertests

Test minimaal:

- publieke endpoints zijn zonder account bereikbaar;
- ongeldig jaar wordt afgewezen;
- adminmutaties zonder login geven 401;
- gewone USER krijgt 403;
- ontbrekende CSRF-token geeft 403;
- geldig create-request geeft 201;
- validatiefouten geven de bestaande foutstructuur;
- delete geeft 204.

### Repository- en migratietests

Gebruik de bestaande MySQL/Testcontainers-aanpak om te controleren:

- Flyway-migratie wordt succesvol toegepast;
- precies-één-doel-check werkt;
- dubbele plaats wordt geweigerd;
- dubbele ontvanger binnen één award wordt geweigerd;
- cascade delete van awardresultaten werkt;
- een gekoppeld nummer of gekoppelde artiest niet stilzwijgend wordt verwijderd.

Deze tests mogen volgens het bestaande projectpatroon worden overgeslagen wanneer geen Docker-daemon beschikbaar is.

### Frontendtests

Test minimaal:

- nieuwste jaar wordt op `/awards` gekozen;
- top 1 en top 3 worden correct weergegeven;
- nummer- en artiestlinks kloppen;
- lege en foutstates worden getoond;
- adminformulier wisselt correct tussen nummer en artiest;
- wisselen van type wist geselecteerde ontvangers;
- top 3 vereist drie unieke selecties;
- create, update en delete verversen de relevante queries.

### Verificatiecommando's

```bash
cd backend && mvn test
cd frontend && npm test
cd frontend && npm run build
```

## 12. Gefaseerde uitvoering

### Fase 1 — Database en domein

1. Controleer het volgende vrije Flyway-versienummer.
2. Voeg `award` en `award_result` met constraints en foreign keys toe.
3. Voeg enum, JPA-entiteiten en repositories toe.
4. Voeg migratie- en repositorytests toe.

Klaar wanneer: Flyway migreert een lege en bestaande testdatabase en Hibernate valideert de mappings.

### Fase 2 — Backendservice en publieke API

1. Voeg response-DTO's toe.
2. Implementeer publieke read-methoden in `AwardService`.
3. Voeg `AwardController` en de twee GET-endpoints toe.
4. Test lege jaren, sortering en DTO-mapping.

Klaar wanneer: een handmatig in de testdatabase geplaatste award publiek als correct jaaroverzicht wordt teruggegeven.

### Fase 3 — Admin-API

1. Voeg `SaveAwardDto` en servervalidatie toe.
2. Implementeer transactioneel create, update en delete.
3. Voeg adminroutes toe.
4. Voeg conflict- en not-foundafhandeling toe.
5. Test autorisatie, CSRF en alle domeinregels.

Klaar wanneer: een admin een top 1 en top 3 kan aanmaken, bewerken en verwijderen en iedere geslaagde mutatie direct via het publieke endpoint zichtbaar is.

### Fase 4 — Publieke frontend

1. Voeg TypeScript-typen en read-methoden aan de API-client toe.
2. Bouw `AwardsPage` met jaarkeuze en URL-route.
3. Voeg de navigatielink toe.
4. Bouw nummer- en artiestweergave plus alle states.
5. Voeg frontendtests toe.

Klaar wanneer: bezoekers zonder account op mobiel en desktop door de beschikbare awardjaren kunnen navigeren.

### Fase 5 — Adminfrontend

1. Voeg mutatiemethoden aan de API-client toe.
2. Voeg de admin-tab en `AwardManagement` toe.
3. Implementeer zoeken, selecteren en rangschikken van ontvangers.
4. Implementeer create, edit en delete.
5. Invalideer publieke caches na mutaties.
6. Voeg componenttests toe.

Klaar wanneer: een admin de volledige feature zonder database-ingreep kan beheren.

### Fase 6 — Documentatie en oplevering

1. Werk het API- en databaseschema in `README.md` bij.
2. Werk relevante projectinformatie in `CLAUDE.md` bij.
3. Voer backendtests, frontendtests en frontendbuild uit.
4. Test handmatig één nummeraward, één artiestaward en één top 3.
5. Maak vóór de productiemigratie een databaseback-up.
6. Deploy backend en frontend samen en controleer de Flyway-migratie.

Klaar wanneer: productie toont de ingevoerde awards, adminbeheer werkt met CSRF en bestaande charts, accounts, reacties en zoekfunctionaliteit blijven werken.

Lokale opleveringsstatus op 28 november 2026:

- `README.md` en `CLAUDE.md` beschrijven de award-API, het databaseschema en de relevante projectconventies;
- alle 150 backendtests slagen in de Java 21-buildcontainer, inclusief de MySQL/Testcontainers-tests en migratie van V8 naar V9;
- alle 27 frontendtests en de productiebuild slagen;
- een geïsoleerde API-smokecheck met een tijdelijke database is geslaagd voor een nummerwinnaar, artiestwinnaar en nummer-top-3, inclusief adminlogin, CSRF en publieke zichtbaarheid zonder sessie;
- de productieback-up en gezamenlijke deployment zijn niet uitgevoerd, omdat daarvoor toegang tot en expliciete context over de productieomgeving nodig is.

## 13. Acceptatiecriteria

De feature is gereed wanneer:

1. een admin een award voor een nummer of artiest kan aanmaken;
2. een award precies één resultaat of een volledige top 3 heeft;
3. de volgorde van een top 3 behouden en publiek correct getoond wordt;
4. create en update atomair zijn en nooit een gedeeltelijke top 3 tonen;
5. een admin een bestaande award kan bewerken en verwijderen;
6. een opgeslagen mutatie zonder publicatiestap publiek zichtbaar is;
7. bezoekers beschikbare jaren kunnen kiezen en awards zonder account kunnen bekijken;
8. nummer- en artiestresultaten naar hun bestaande detailpagina linken;
9. ongeldige combinaties door backend en database worden geweigerd;
10. adminmutaties door rolcontrole en CSRF beschermd zijn;
11. backendtests, frontendtests en frontendbuild slagen;
12. README en projectdocumentatie de nieuwe endpoints en tabellen beschrijven.

## 14. Mogelijke latere uitbreidingen

Voeg onderstaande zaken alleen toe wanneer daar een concrete behoefte voor ontstaat:

- `display_order` om awards handmatig te herschikken;
- toelichting of jurytekst per award;
- opgeslagen punten bij objectieve awards;
- aparte awardcategorieën voor overzichten over meerdere jaren;
- awardbadges op nummer- en artiestpagina's;
- nominaties of publieksstemmen;
- concept- en publicatiestatus;
- gedeelde plaatsen;
- andere ontvangerstypen dan nummer en artiest.

Deze uitbreidingen zijn niet nodig voor het huidige datamodel. Het resultaatmodel met een aparte `award_result`-tabel biedt voldoende ruimte om later gericht uit te breiden zonder de eerste versie nu ingewikkelder te maken.
