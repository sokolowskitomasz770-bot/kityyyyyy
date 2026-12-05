# Kity (Paper 1.21.11 + LuckPerms)

## Budowanie
Wymagane: JDK 21 i Maven.

    mvn clean package

Gotowy plik: `target/Kity-1.0.0.jar` -> wrzuc do folderu `plugins/` i zrestartuj serwer.

## Szybki start
1. Ustaw w ekwipunku to, co ma byc w kicie.
2. `/akit create start 3600` (cooldown w sekundach).
3. `/akit seticon start` (z przedmiotem w rece), `/akit setname start &a&lStart`.
4. Nadaj dostep w LuckPerms:

       /lp group default permission set kity.kit.start true
       /lp group vip permission set kity.kit.vip true

5. Gracze: `/kit` otwiera menu GUI (LPM = odbierz, PPM = podglad), `/kit start` odbiera od razu.

## Uprawnienia
- `kity.use` - uzywanie /kit (domyslnie wszyscy)
- `kity.kit.<nazwa>` - dostep do kitu
- `kity.cooldown.<nazwa>.<sek>` - krotszy cooldown dla rangi, np. `/lp group vip permission set kity.cooldown.start.1800 true`
- `kity.bypass.cooldown` - brak cooldownu
- `kity.admin` - /akit
