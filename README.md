# AdwentCalendars 🎄

Plugin (Paper / Purpur / Folia-nie, **1.21.4+**) z trzema kalendarzami adwentowymi w 3D i własną paczką tekstur:

1. **Mały Kalendarz Adwentowy** – 12 drzwiczek, skala 1.0
2. **Duży Kalendarz Adwentowy** – 24 drzwiczki, skala 1.8, świeczki
3. **Ogromny Kalendarz Adwentowy** – 24 drzwiczki, skala 3.0, świeczki, krzaki z bombkami, więcej lampek

Domek z drewnianym dachem, czerwonymi gwiazdami, lampkami, czerwone drzwiczki z numerami. Po otwarciu widać w środku klucz / blok „?” / prezent.
Każdy gracz ma własny postęp i widzi własne otwarte drzwiczki.

## Co nowego w wersji 1.2
**Dla graczy**
- `/kalendarz` otwiera widok kalendarza: najbliższy (w promieniu 16 bloków) albo wybór z listy. Każdy dzień ma stan: ✔ odebrany (ikona nagrody), ★ gotowy do odebrania (świecąca skrzynia), 🔒 zablokowany (z datą odblokowania), szary = niemożliwy do nadrobienia. Pasek postępu na górze.
- LPM na dzień odbiera nagrodę, PPM pokazuje podgląd (co dokładnie dostaniesz).
- Klik w drzwiczki w świecie otwiera okno podglądu nagrody z przyciskiem „Odbierz nagrodę!” (wyłączysz w ustawieniach: *Okno odbioru nagrody*).
- Skrzynia nagród: jeśli ekwipunek jest pełny, reszta nagrody nie leży na ziemi, tylko czeka. Odbierasz ją przyciskiem w menu albo `/kalendarz odbierz`.
- Po wejściu na serwer gracz dostaje przypomnienie o dostępnych drzwiczkach i nieodebranych nagrodach.

**Dla adminów**
- *Gracze i postęp* w menu kalendarza: lista graczy, a po kliknięciu postęp jednego gracza. Klik na dzień oznacza go jako otwarty/zamknięty, SHIFT przyznaje nagrodę online'owemu graczowi. Są też przyciski „otwórz wszystkie”, „zamknij wszystkie” i czyszczenie jego skrzyni nagród.
- *Ostatnia aktywność* w menu głównym: kto i kiedy otworzył które drzwiczki.
- Edytor nagród: kopiowanie nagrody na następny dzień albo na wszystkie dni.
- Nowe ustawienia: okno odbioru nagrody, przypomnienie po wejściu.

## Wersja 1.1
- Śnieg na dachu, na podstawie i na drzwiczkach, nowe drzwiczki (panel, złote nity), iskry nad płomieniami świec
- Panel admina w świątecznym motywie (czerwono-białe i zielono-białe ramki), gradienty w nazwach opcji, paski postępu
- Tytuł na ekranie i lista otrzymanych przedmiotów po otwarciu drzwiczek
- Duplikowanie kalendarza (`/adwent clone <id>` lub przycisk w panelu), przywracanie skali domyślnej, przełącznik kolejności drzwiczek
- Automatyczna naprawa: jeśli encje kalendarza znikną (np. po `/kill @e`), plugin odtwarza je sam w ciągu 5 s
- Ochrona przed spamem klikania w drzwiczki

## Instalacja
1. Zbuduj plugin (patrz niżej) i wrzuć `AdwentCalendars-1.1.0.jar` do `plugins/`.
2. Uruchom serwer. W `plugins/AdwentCalendars/` pojawi się `AdwentPack.zip` (paczka tekstur) i log z jej SHA-1.
3. **Paczka tekstur** – gracze muszą ją mieć. Dwie opcje w `config.yml`:
   - `resource-pack.url` – wrzuć `AdwentPack.zip` na dowolny hosting (np. GitHub Releases, własny WWW) i wklej link,
   - albo `resource-pack.self-host.enabled: true` + `port` + `public-address` – plugin sam udostępni paczkę (otwórz port TCP).
   Paczka wysyła się przy wejściu; ręcznie: `/adwent pack`.
4. `/adwent` – panel administracyjny.

## Budowanie
- **Maven:** `mvn package` → `target/AdwentCalendars-1.1.0.jar` (Java 21)
- **Bez instalowania czegokolwiek:** wrzuć ten folder na GitHub – workflow `.github/workflows/build.yml` zbuduje jar (zakładka *Actions* → *Artifacts*).

## Stawianie
- `/adwent place small|large|huge [nazwa]` – stawia przed Tobą, przodem do Ciebie
- `/adwent give small|large|huge [gracz]` – daje przedmiot; **PPM na blok** stawia kalendarz
- albo w panelu `/adwent` (LPM = postaw, PPM = daj przedmiot)

## Panel admina (`/adwent`)
**Menu główne** – lista wszystkich kalendarzy, stawianie nowych, edytor nagród, ustawienia globalne, reload.
**Menu kalendarza** (też: SHIFT + PPM na dowolne drzwiczki):
- powiększanie/zmniejszanie (LPM ±0.25, PPM ±0.05, SHIFT ±1.0) lub dokładna wartość z czatu
- obrót ±90°, przeniesienie na swoją pozycję, teleport
- zmiana typu (Mały/Duży/Ogromny), tasowanie kolejności drzwiczek
- tryb: wg daty (grudzień) / dowolnie; **symulowany dzień** do testów
- własny napis nad kalendarzem (MiniMessage), statystyki
- reset postępu wszystkich graczy, usuwanie (SHIFT + klik)

**Edytor nagród** – osobno dla każdego typu i dnia: wrzucasz przedmioty do slotów, dodajesz komendy z konsoli (`{player}`, `{uuid}`, `{day}`, `{calendar}`), wiadomość dla gracza, reset do domyślnych. Zapis przy zamknięciu.
**Ustawienia globalne** – jasność, dźwięki, efekty, ogłoszenia, śnieg, napisy, nadrabianie zaległości.

## Komendy graczy
`/kalendarz` (menu), `/kalendarz odbierz` (skrzynia nagród), `/adwent pack` (paczka tekstur).

## Komendy admina
`/adwent help` pokazuje wszystko: `place, give, list, remove, tp, scale, rotate, move, type, label, mode, day, reset, open, reward, pack, reload`.
Uprawnienia: `adwent.use` (domyślnie wszyscy), `adwent.admin` (op).

## Gdyby coś wyglądało źle
- **Kalendarz stoi tyłem** → `rotation-offset: 180` w `config.yml` i `/adwent reload`.
- **Fioletowo-czarne kratki / brak modeli** → gracz nie ma paczki (`/adwent pack`) lub ma starszy klient niż 1.21.4.
- **Inna wersja MC** → w `tools/generate_pack.py` zmień `pack_format`, uruchom skrypt, zbuduj ponownie.
- Tekstury i modele możesz edytować w `resourcepack/` albo zmienić w `tools/generate_pack.py` i wygenerować od nowa.
