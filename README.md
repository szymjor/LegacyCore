# LegacyCore 0.1.1 - niezale�ny mod loader dla Minecraft Java 1.8.9

Nazwa robocza. Eksperymentalny rdze� napisany od zera, bez Forge, Fabric, Mixin ani LaunchWrappera. Nie zawiera gry ani jej zasob�w.

## Co dzia�a w prototypie
- Bootstrap i przekazywanie argument�w do g��wnej klasy programu.
- W�asny ClassLoader z transformacj� klas gry przed ich zdefiniowaniem.
- Wykrywanie JAR z metadanymi legacycore.properties; kolejno�� zale�no�ci, wykrywanie cykli i duplikat�w.
- Minimalne publiczne API v1 i przyk�adowy mod.
- Kompilacja do Java 8 bytecode przy u�yciu JDK 9+; testy uruchomione na JDK 21.
- Generator profilu launchera: niczego nie nadpisuje, wymaga istniej�cej oficjalnej instalacji 1.8.9.

## Uruchomienie eksperymentalne
1. W oficjalnym Minecraft Launcher zainstaluj i uruchom raz czyst� wersj� 1.8.9.
2. Rozpakuj ca�e archiwum. W PowerShell uruchom z tego katalogu:

    .\install-profile.ps1 -MinecraftRoot "$env:APPDATA\.minecraft"

3. Uruchom ponownie launcher, utw�rz now� instalacj� i wybierz legacycore-1.8.9-0.1.1. Ustaw osobny katalog gry, np. %APPDATA%\.minecraft-legacycore, oraz aktualny, wspierany runtime Java 8.
4. Uruchom. Opcjonalnie skopiuj dist/hello-mod.jar do podkatalogu legacycore-mods we wskazanym katalogu gry.
5. Sprawd� log launchera. Bootstrap nie zapisuje token�w ani nie zmienia argument�w uwierzytelnienia.

UWAGA: integracja z prawdziwym Minecraftem i oficjalnym launcherem nie zosta�a jeszcze sprawdzona. Profil jest eksperymentalny; nie zast�puje zwyk�ej instalacji. W szczeg�lno�ci nie obiecujemy dzia�ania Java 21/25 z sam� gr�. U�ywaj zaufanych mod�w: Java JAR wykonuje kod z uprawnieniami u�ytkownika, brak sandboxa.

## Kompilacja

    .\build.ps1 -JavaHome 'C:\path\to\jdk-21'

Skrypt buduje loader, przyk�adowy mod oraz uruchamia cztery scenariusze na syntetycznej klasie testowej (nie kodzie gry).

## Tworzenie mod�w
Zale�no�� kompilacji: dist/legacycore-loader-0.1.1.jar. Implementuj dev.legacycore.api.Mod i do��cz legacycore.properties do g��wnego katalogu JAR:

    id=hello
    version=0.1.1
    api=1
    entrypoint=example.HelloMod
    depends=

W zale�no�ciach podaj identyfikatory rozdzielone przecinkiem. Faza initialize jest przeznaczona do rejestracji transformer�w, nie do �adowania klas gry. Transformery otrzymuj� nazw� binarn� i bytecode, zwracaj� zmienione bajty lub null. Nie jest to jeszcze pe�ny system hook�w ani remapowania.

## Ograniczenia i kolejne kroki
- Najpierw test rzeczywistego launchera i gry na Java 8; poprawki zabezpiecze� i aktualizacja zale�no�ci przed multiplayer.
- Wsp�lny classpath dla mod�w; brak izolacji, semantycznych zakres�w wersji i wykrywania kolizji klas. Brak event bus.
- Transformacje obejmuj� pakiet net.minecraft i obfuskowane klasy bez pakietu; brak pe�nego remapowania, weryfikacji transformacji oraz obs�ugi konflikt�w. Zmodyfikowany kod nie zachowuje to�samo�ci podpisu oryginalnego wydawcy.
- Nast�pnie osobny modu� poprawek, mapowania, pomiary frametime, profilowanie, migracja LWJGL 3 i Java 21/25. Nie zak�adamy poprawy FPS przed pomiarami.

## Modrinth App (zalecane na tym komputerze)
Wersja 0.1.1 dodaje alternatywny bootstrap typu Java Agent. Nie wymaga Forge ani Fabric, nie zmienia plik�w gry i korzysta z uruchamiania oraz uwierzytelniania Modrinth.

1. W Modrinth utw�rz now� instancj� "LegacyCore Test", Minecraft 1.8.9, loader Vanilla. Uruchom j� raz bez agenta.
2. W ustawieniach TEJ instancji przejd� do Java and memory / Java arguments. Zachowaj istniej�ce argumenty i dodaj:
   
    -javaagent:C:\pelna\sciezka\do\dist\legacycore-loader-0.1.1.jar

   Je�li �cie�ka zawiera spacje, umie�� ca�y argument w cudzys�owie. Nie dodawaj argumentu globalnie ani do profilu Forge.
3. Wybierz Java 8. Zapisz i ponownie uruchom instancj�. W logach szukaj "LegacyCore 0.1.1 AGENT READY".
4. Katalog legacycore-mods w katalogu instancji tworzy agent. Skopiuj do niego dist/hello-mod.jar i uruchom ponownie. W razie problemu usu� argument -javaagent z tej instancji.
5. Agent domy�lnie u�ywa katalogu roboczego JVM; je�eli jest inny ni� katalog instancji, podaj jawnie katalog po znaku = w argumencie JVM.

W trybie agenta mody s� do��czane do systemowego classloadera, transformacje wykonuje java.lang.instrument. Nie ma izolacji mod�w ani sandboxa. Nie nale�y ��czy� obu tryb�w uruchamiania.

## Wyniki weryfikacji 0.1.1
- Bootstrap: test syntetyczny, zale�no�ci, transformacje, argumenty.
- Java Agent: syntetyczny test na Java 21 i Java 8 (Zulu z Modrinth).
- Zale�no�ci: poprawne odrzucanie braku zale�no�ci, cykli i duplikat�w.
- Lokalny plik gry 1.8.9: SHA-1 zgodny z metadanymi Mojang.
- Sonda na Java 8: agent za�adowa� przyk�adowy mod i prawdziw� klas� net.minecraft.client.main.Main bez jej uruchamiania. Nie wykonano pe�nego startu klienta, logowania, renderowania ani testu serwera.


## Aktualny status (Prism Launcher)

Modrinth App 0.24.0 odrzuca zewnętrzne argumenty `-javaagent` (zgłoszenie modrinth/code#8584). Do testów zalecamy Prism Launcher, instancję vanilla Minecraft 1.8.9 i Java 8. W ustawieniach Java instancji należy dodać `-javaagent:<pełna-ścieżka-do>/legacycore-loader-0.1.1.jar`. Opcjonalny argument `=<katalog-gry>` jawnie wskazuje katalog instancji.

Potwierdzono start klienta w Prism i osobny test Java 8, w którym agent zainicjalizował `hello-mod.jar` z katalogu instancji. Transformacje podczas pełnej rozgrywki, multiplayer oraz wzrost FPS pozostają niezweryfikowane. Nie udostępniamy plików Minecrafta ani logów użytkownika.
