@echo off
setlocal EnableDelayedExpansion
set "APP_VERSION=0.9.9-beta"
title OnePlus Clean-Up v%APP_VERSION% - OxygenOS / ColorOS - per ADB
color 0B
REM ============================================================
REM  OnePlus Clean-Up fuer Windows (OxygenOS / ColorOS) - Ersatz fuer Canta + App Manager
REM  "einfrieren" = pm disable-user --user 0   (nichts wird geloescht)
REM  Rueckgaengig: Menuepunkt 4 oder 7.  Hilfe: ANLEITUNG-BAT.txt
REM ============================================================
set "SAFE_LIST=android.autoinstalls.config.oneplus com.android.egg com.android.email.partnerprovider com.android.microdroid.empty_payload com.android.providers.partnerbookmarks com.android.systemui.accessibility.accessibilitymenu com.android.traceur com.coloros.accessibilityassistant com.coloros.activation com.coloros.childrenspace com.coloros.colordirectservice com.coloros.floatassistant com.coloros.ocs.opencapabilityservice com.coloros.operationManual com.coloros.video com.facebook.appmanager com.facebook.services com.facebook.system com.google.ambient.streaming com.google.android.accessibility.switchaccess com.google.android.adservices.api com.google.android.apps.nbu.files com.google.android.apps.restore com.google.android.apps.safetyhub com.google.android.apps.tachyon com.google.android.apps.wellbeing com.google.android.as.oss com.google.android.federatedcompute com.google.android.gms.location.history com.google.android.gms.supervision com.google.android.ondevicepersonalization.services com.google.ar.core com.google.ar.lens com.google.mainline.adservices com.heytap.browser com.heytap.colorfulengine com.heytap.mydevices com.heytap.yoli com.microsoft.appmanager com.microsoft.deviceintegrationservice com.microsoftsdk.crossdeviceservicebroker com.oneplus.oshare com.oplus.aicall com.oplus.aimemory com.oplus.aiwriter com.oplus.bttestmode com.oplus.engineercamera com.oplus.engineermode com.oplus.engineernetwork com.oplus.games com.oplus.lfeh com.oplus.location com.oplus.logkit com.oplus.metis com.oplus.obrain com.oplus.onetrace com.oplus.postmanservice com.oplus.remotecontrol com.oplus.statistics.rom com.oplus.vdc com.oplus.wifibackuprestore com.oppo.quicksearchbox com.qti.dcf com.qti.qcc com.qualcomm.qti.qms.service.trustzoneaccess com.qualcomm.qti.xrcb com.qualcomm.qti.xrvd.service com.qualcomm.uimremoteclient com.qualcomm.uimremoteserver com.wapi.wapicertmanage net.oneplus.weather"
set "OPT_LIST=com.android.chrome com.android.hotwordenrollment.okgoogle com.android.hotwordenrollment.xgoogle com.coloros.scenemode com.coloros.smartsidebar com.google.android.apps.photos com.google.android.odad com.google.android.projection.gearhead com.heytap.mcs com.oneplus.account com.oplus.customize.coreapp com.oplus.dmp com.oplus.eid com.oplus.encryption com.oplus.healthservice com.oplus.stdsp com.qualcomm.atfwd com.qualcomm.location com.qualcomm.qti.powersavemode com.google.android.apps.work.clouddpc com.qualcomm.qti.uimGbaApp com.google.android.healthconnect.controller com.oplus.locationproxy"
set "NEVER_LIST=com.google.android.apps.messaging com.google.android.calendar com.google.android.contacts com.google.android.dialer com.google.android.gm com.google.android.inputmethod.latin com.google.android.overlay.modules.healthfitness.forframework com.oplus.powermonitor com.oplus.sauhelper"
set "APPOPS_LIST=com.oplus.statistics.rom com.oplus.logkit com.oplus.onetrace com.oplus.postmanservice com.oplus.ocloud"
set "CRITICAL=com.android.systemui com.android.settings com.android.launcher com.android.launcher3 com.android.phone com.android.shell com.android.packageinstaller com.google.android.packageinstaller"

set "SCRIPT_DIR=%~dp0"
if exist "!SCRIPT_DIR!platform-tools\adb.exe" set "PATH=!SCRIPT_DIR!platform-tools;!PATH!"
if exist "!SCRIPT_DIR!platform-tools\adb.bat" set "PATH=!SCRIPT_DIR!platform-tools;!PATH!"
if exist "%LOCALAPPDATA%\Android\Sdk\platform-tools\adb.exe" set "PATH=%LOCALAPPDATA%\Android\Sdk\platform-tools;%PATH%"
where adb >nul 2>nul
if errorlevel 1 goto :no_adb

set "DEVS="
set "UNAUTH="
for /f "skip=1 tokens=1,2" %%a in ('adb devices') do (
    if /i "%%b"=="device" set "DEVS=!DEVS! %%a"
    if /i "%%b"=="unauthorized" set "UNAUTH=1"
)
if not defined DEVS if defined UNAUTH goto :unauthorized
if not defined DEVS goto :no_device
set "DEVARG="
set /a ND=0
for %%d in (!DEVS!) do (
    if not defined DEVARG set "DEVARG=-s %%d"
    set /a ND+=1
)
if !ND! GTR 1 (
    echo [!] !ND! Telefone/Emulatoren angeschlossen. Bitte nur EIN Geraet anstecken.
    echo.
    pause
    exit /b 1
)
for /f "delims=" %%m in ('adb shell getprop ro.product.model 2^>nul') do set "MODEL=%%m"
for /f "delims=" %%v in ('adb shell getprop ro.build.version.release 2^>nul') do set "AVER=%%v"
echo [i] OnePlus Clean-Up v%APP_VERSION%
echo [i] Geraet: !MODEL!  (Android !AVER!)
echo [i] Bildschirm entsperrt lassen, Kabel nicht ziehen.

:menu
echo.
echo ============================================================
echo   OnePlus Clean-Up  v%APP_VERSION%  (OxygenOS / ColorOS)
echo ============================================================
echo   1  UEBERSICHT     Was ist vorhanden/gesperrt (aendert nichts)
echo   2  SICHER         71 Pakete einfrieren (alle oder selbst auswaehlen)
echo   3  OPTIONAL       plus 23 Pakete (alle oder selbst auswaehlen)
echo   4  RESET          alles wieder aktivieren
echo   5  APP-OPS        Hintergrund der Telemetrie-Dienste sperren
echo   6  APP-OPS RESET  zuruecksetzen
echo   7  EINZELN        beliebige Pakete suchen, einfrieren, freigeben
echo   8  STATUS         Kontrolle nach Update: App-Ops + Einfrier-Log (aendert nichts)
echo   0  Beenden
echo.
set "CHOICE="
set /p "CHOICE=Deine Wahl: "
if not defined CHOICE goto :menu
if "%CHOICE%"=="1" goto :overview
if "%CHOICE%"=="2" goto :safe
if "%CHOICE%"=="3" goto :optional
if "%CHOICE%"=="4" goto :reset
if "%CHOICE%"=="5" goto :appops
if "%CHOICE%"=="6" goto :appops_off
if "%CHOICE%"=="7" goto :single
if "%CHOICE%"=="8" goto :status
if "%CHOICE%"=="0" exit /b 0
echo Unbekannte Auswahl.
goto :menu

:overview
cls
echo UEBERSICHT - es wird nichts veraendert
call :dump
if errorlevel 1 goto :menu
echo.
echo --- SICHER ---
for %%p in (%SAFE_LIST%) do call :tag %%p
echo.
echo --- OPTIONAL ---
for %%p in (%OPT_LIST%) do call :tag %%p
echo.
echo --- NIE ANFASSEN ---
for %%p in (%NEVER_LIST%) do call :tag %%p
echo.
call :cleanup
pause
goto :menu

:safe
cls
echo SICHERE LISTE einfrieren (71 Pakete)
echo Bei "w" wird jedes vorhandene, noch aktive Paket einzeln abgefragt.
call :askmode "Sichere Liste" nok
if not defined SELMODE goto :menu
set "SELSAFE=!SELMODE!"
echo.
set /a OK=0
set /a SKIP=0
set /a FAIL=0
set /a NO=0
call :dump
if errorlevel 1 goto :menu
set "SELMODE=!SELSAFE!"
for %%p in (%SAFE_LIST%) do call :pick %%p
echo.
echo Ergebnis: %OK% eingefroren, %NO% abgewaehlt, %SKIP% nicht vorhanden, %FAIL% fehlgeschlagen
goto :done

:optional
cls
echo OPTIONAL - sichere Liste PLUS die 23 optionalen Pakete
echo Dabei unter anderem: Chrome, Fotos, Android Auto, eID, PRIVATER SAFE
echo (Inhalt danach nicht mehr erreichbar), Schrittzaehler, Arbeitsprofil.
echo Beide Gruppen lassen sich getrennt waehlen: alle, selbst auswaehlen oder keins.
call :askmode "Sichere Liste (71)" k
if not defined SELMODE goto :menu
set "SELSAFE=!SELMODE!"
call :askmode "Optionale Liste (23)" k
if not defined SELMODE goto :menu
set "SELOPT=!SELMODE!"
if /i "!SELSAFE!!SELOPT!"=="kk" (
    echo Nichts ausgewaehlt, nichts geaendert.
    pause
    goto :menu
)
echo.
set /a OK=0
set /a SKIP=0
set /a FAIL=0
set /a NO=0
call :dump
if errorlevel 1 goto :menu
if /i not "!SELSAFE!"=="k" echo --- SICHER ---
set "SELMODE=!SELSAFE!"
for %%p in (%SAFE_LIST%) do call :pick %%p
if /i not "!SELOPT!"=="k" echo --- OPTIONAL ---
set "SELMODE=!SELOPT!"
for %%p in (%OPT_LIST%) do call :pick %%p
echo.
echo Ergebnis: %OK% eingefroren, %NO% abgewaehlt, %SKIP% nicht vorhanden, %FAIL% fehlgeschlagen
goto :done

:reset
cls
echo RESET - alles wieder aktivieren
echo Betrifft nur Pakete, die dieses Skript eingefroren oder in Menue 7 entfernt/stillgelegt hat.
echo Mit Canta deinstallierte Apps holt "pm install-existing" zurueck (siehe Anleitung).
call :confirm
if /i not "%GO%"=="j" goto :menu
echo.
set /a OK=0
call :dump
if errorlevel 1 goto :menu
for %%p in (%SAFE_LIST% %OPT_LIST%) do call :thaw %%p
if exist "%~dp0eingefroren.log" (
    for /f "usebackq delims=" %%p in ("%~dp0eingefroren.log") do call :thaw %%p
)
set /a RFAIL=0
if exist "%~dp0entfernt.log" (
    for /f "usebackq delims=" %%p in ("%~dp0entfernt.log") do call :restorepkg %%p
)
set /a SFAIL=0
if exist "%~dp0stillgelegt.log" (
    for /f "usebackq delims=" %%p in ("%~dp0stillgelegt.log") do call :unneutralize %%p
)
echo.
echo Ergebnis: %OK% Pakete wieder aktiviert bzw. zurueckgeholt
del "%~dp0eingefroren.log" >nul 2>nul
REM Die Logs nur loeschen, wenn alles zurueckkam - sonst geht der Rueckweg verloren
if %RFAIL% EQU 0 del "%~dp0entfernt.log" >nul 2>nul
if %SFAIL% EQU 0 del "%~dp0stillgelegt.log" >nul 2>nul
goto :done

:appops
cls
echo APP-OPS - Hintergrund und Wakelocks der Telemetrie-Dienste sperren
echo Kein Deinstallieren, nichts wird geloescht. Mit 6 rueckgaengig.
call :confirm
if /i not "%GO%"=="j" goto :menu
echo.
call :dump
if errorlevel 1 goto :menu
set /a OK=0
set /a FAIL=0
set /a SKIP=0
set /a FROZ=0
for %%p in (%APPOPS_LIST%) do (
    for %%o in (RUN_ANY_IN_BACKGROUND RUN_IN_BACKGROUND WAKE_LOCK) do call :setop %%p %%o ignore
)
echo.
echo Ergebnis: %OK% gesperrt, %FROZ% eingefroren ^(Sperre unnoetig^), %FAIL% vom Telefon abgelehnt, %SKIP% nicht vorhanden
if %FAIL% GTR 0 call :refusedhint
goto :done

:status
cls
echo STATUS - aendert nichts. Nach einem System-Update hier pruefen, ob alles noch aus ist.
call :dump
if errorlevel 1 goto :menu
echo.
echo --- APP-OPS (Menue 5) ---   [ok] = gesperrt, [OFFEN] = nicht gesperrt
set /a SOK=0
set /a SOPEN=0
set /a SMISS=0
for %%p in (%APPOPS_LIST%) do (
    for %%o in (RUN_ANY_IN_BACKGROUND RUN_IN_BACKGROUND WAKE_LOCK) do call :getop %%p %%o
)
echo   %SOK% gesperrt, %SOPEN% offen, %SMISS% nicht vorhanden
echo.
echo --- EINGEFROREN / ENTFERNT / STILLGELEGT (eingefroren.log, entfernt.log, stillgelegt.log) ---
set /a LOK=0
set /a LBACK=0
set "SEEN= "
if exist "%~dp0eingefroren.log" (
    for /f "usebackq delims=" %%p in ("%~dp0eingefroren.log") do call :chkfrozen %%p
)
if exist "%~dp0entfernt.log" (
    for /f "usebackq delims=" %%p in ("%~dp0entfernt.log") do call :chkremoved %%p
)
if exist "%~dp0stillgelegt.log" (
    for /f "usebackq delims=" %%p in ("%~dp0stillgelegt.log") do call :chksuspended %%p
)
if "%LOK%%LBACK%"=="00" echo   Kein Log vorhanden - dann zeigt Menue 1 den Stand der Listen.
echo   %LOK% weiter eingefroren/entfernt/stillgelegt, %LBACK% wieder aktiv
if %SOPEN% GTR 0 echo   Tipp: Menue 5 erneut ausfuehren. Steht dort "abgelehnt", Paket per Menue 7 einfrieren.
if %LBACK% GTR 0 echo   Tipp: Menue 2/3 bzw. 7 erneut ausfuehren - Details: Menue 1.
call :cleanup
pause
goto :menu

:getop
call :haspkg %~1
if not defined FOUND (
    echo   %~1  %~2  [nicht auf dem Geraet]
    set /a SMISS+=1
    exit /b 0
)
call :isfrozen %~1
if defined FROZEN (
    echo   %~1  %~2  [ok - eingefroren]
    set /a SOK+=1
    exit /b 0
)
call :readop %~1 %~2
if "%OPSTATE%"=="ignore" (
    echo   %~1  %~2  [ok]
    set /a SOK+=1
) else (
    echo   %~1  %~2  [OFFEN]
    echo       Telefon meldet:!OPRAW!
    set /a SOPEN+=1
)
exit /b 0

:readop
REM Liest den Modus eines App-Ops. Alle Zeilen werden ausgewertet: Android meldet
REM getrennt "Uid mode: OP: ..." und "OP: ..." (Paket). Gesperrt, sobald eine Ebene ignore/deny ist.
set "OPSTATE=offen"
set "OPRAW="
for /f "delims=" %%r in ('adb %DEVARG% shell cmd appops get %~1 %~2 2^>^&1') do (
    set "OPL=%%r"
    set "OPRAW=!OPRAW! %%r"
    if not "!OPL:: ignore=!"=="!OPL!" set "OPSTATE=ignore"
    if not "!OPL:: deny=!"=="!OPL!" set "OPSTATE=ignore"
)
if not defined OPRAW set "OPRAW= keine Ausgabe"
exit /b 0

:haspkg
set "FOUND="
for /f "usebackq delims=" %%r in ("%~dp0opdb_pk.txt") do if /i "%%r"=="package:%~1" set "FOUND=1"
exit /b 0

:isfrozen
REM Eingefrorene Pakete laufen ueberhaupt nicht - eine App-Ops-Sperre ist dann unnoetig
set "FROZEN="
for /f "usebackq delims=" %%r in ("%~dp0opdb_pd.txt") do if /i "%%r"=="package:%~1" set "FROZEN=1"
exit /b 0

:refusedhint
echo.
echo "Abgelehnt" heisst: Das Telefon nimmt den Befehl an, speichert ihn aber nicht
echo ^(Antwort "No operations"^). OnePlus schuetzt manche eigenen Systempakete so.
echo Das laesst sich per ADB nicht erzwingen. Wirksame Alternative: das Paket ueber
echo Menue 7 einfrieren - dann laeuft es gar nicht mehr, auch nicht im Hintergrund.
echo Menue 4 holt es jederzeit zurueck.
exit /b 0

:chkfrozen
if not "!SEEN: %~1 =!"=="!SEEN!" exit /b 0
set "SEEN=!SEEN!%~1 "
set "FOUND="
for /f "usebackq delims=" %%r in ("%~dp0opdb_pk.txt") do if /i "%%r"=="package:%~1" set "FOUND=1"
if not defined FOUND exit /b 0
set "FOUND="
for /f "usebackq delims=" %%r in ("%~dp0opdb_pd.txt") do if /i "%%r"=="package:%~1" set "FOUND=1"
if defined FOUND (
    set /a LOK+=1
) else (
    echo   %~1  [WIEDER AKTIV]
    set /a LBACK+=1
)
exit /b 0

:chkremoved
if not "!SEEN: %~1 =!"=="!SEEN!" exit /b 0
set "SEEN=!SEEN!%~1 "
call :haspkg %~1
if defined FOUND (
    echo   %~1  [WIEDER DA]  - z.B. nach einem Update; in Menue 7 erneut entfernen
    set /a LBACK+=1
) else (
    set /a LOK+=1
)
exit /b 0

:chksuspended
if not "!SEEN: %~1 =!"=="!SEEN!" exit /b 0
set "SEEN=!SEEN!%~1 "
call :haspkg %~1
if not defined FOUND exit /b 0
call :issuspended %~1
if defined SUSP (
    set /a LOK+=1
) else (
    echo   %~1  [WIEDER AKTIV]  - war stillgelegt; in Menue 7 erneut stilllegen
    set /a LBACK+=1
)
exit /b 0

:appops_off
cls
echo APP-OPS zuruecksetzen
call :confirm
if /i not "%GO%"=="j" goto :menu
echo.
call :dump
if errorlevel 1 goto :menu
set /a OK=0
set /a FAIL=0
set /a SKIP=0
set /a FROZ=0
for %%p in (%APPOPS_LIST%) do (
    for %%o in (RUN_ANY_IN_BACKGROUND RUN_IN_BACKGROUND WAKE_LOCK) do call :setop %%p %%o allow
)
echo.
echo Ergebnis: %OK% zurueckgesetzt, %FAIL% nicht uebernommen, %SKIP% nicht vorhanden
goto :done

:single
cls
echo EINZELN - beliebige Pakete einfrieren oder freigeben
echo   Paketname eingeben, z.B. com.heytap.browser
echo   ?wort  = installierte Pakete suchen, z.B. ?heytap  (nur ? = alle)
echo   Enter ohne Eingabe = zurueck zum Menue
echo   System-Basis und "Nie anfassen"-Liste: nur Freigeben moeglich, kein Einfrieren.
echo   Laesst das Telefon ein Paket nicht einfrieren, bietet das Skript "entfernen" an,
echo   und wenn auch das abgelehnt wird, "stilllegen".
echo   Alles hier Eingefrorene, Entfernte oder Stillgelegte holt Menuepunkt 4 zurueck.
:single_loop
echo.
set "PKG="
set /p "PKG=Paketname oder ?suche: "
if not defined PKG goto :menu
set "BAD="
if not "%PKG%"=="%PKG: =%" set "BAD=1"
if not "%PKG%"=="%PKG:&=%" set "BAD=1"
if not "%PKG%"=="%PKG:|=%" set "BAD=1"
if not "%PKG%"=="%PKG:<=%" set "BAD=1"
if not "%PKG%"=="%PKG:>=%" set "BAD=1"
if defined BAD (
    echo [x] Ungueltige Eingabe.
    goto :single_loop
)
if "%PKG:~0,1%"=="?" goto :single_search
if "%PKG%"=="%PKG:.=%" (
    echo [x] Ungueltiger Paketname - er enthaelt immer Punkte, z.B. com.heytap.browser
    goto :single_loop
)
set "LOCKED="
for %%n in (%NEVER_LIST% %CRITICAL%) do if /i "%PKG%"=="%%n" set "LOCKED=1"
call :pkgstate %PKG%
if "%STATE%"=="fehlt" (
    echo [x] %PKG% ist nicht auf dem Geraet. Tipp: mit ?teil suchen.
    goto :single_loop
)
if "%STATE%"=="entfernt" goto :single_removed
if "%STATE%"=="stillgelegt" goto :single_suspended
echo     Status: %STATE%
set "MODE="
if defined LOCKED (
    echo     Gesperrt ^(System-Basis bzw. "Nie anfassen"^): nur Freigeben moeglich.
    set /p "MODE=f = freigeben / Enter = nichts: "
) else (
    set /p "MODE=e = einfrieren / f = freigeben / Enter = nichts: "
)
if defined LOCKED if /i "%MODE%"=="e" set "MODE="
if /i "%MODE%"=="f" (
    adb %DEVARG% shell pm enable --user 0 !PKG! >nul 2>nul
    call :isoff !PKG!
    if defined OFF (
        echo [x] Freigeben hat nicht geklappt.
    ) else (
        echo [+] !PKG!
        call :unlog eingefroren.log !PKG!
    )
    goto :single_loop
)
if /i not "%MODE%"=="e" (
    echo Nichts geaendert.
    goto :single_loop
)
call :prep
set "DRAW="
for /f "delims=" %%r in ('adb %DEVARG% shell pm disable-user --user 0 %PKG% 2^>^&1') do if not defined DRAW set "DRAW=%%r"
call :isoff %PKG%
if defined OFF (
    echo [=] %PKG%
    echo %PKG%>>"%~dp0eingefroren.log"
    goto :single_loop
)
echo [x] Einfrieren klappt nicht. Telefon meldet: !DRAW!
call :offerremove %PKG%
goto :single_loop

:single_removed
echo     Status: entfernt ^(fuer den Nutzer, Systemkopie ist noch da^)
set "MODE="
set /p "MODE=f = zurueckholen / Enter = nichts: "
if /i not "%MODE%"=="f" (
    echo Nichts geaendert.
    goto :single_loop
)
set /a RFAIL=0
call :restorepkg %PKG%
if %RFAIL% EQU 0 call :unlog entfernt.log %PKG%
goto :single_loop

:single_suspended
echo     Status: stillgelegt ^(pausiert, laesst sich nicht oeffnen^)
set "MODE="
if defined LOCKED (
    set /p "MODE=f = freigeben / Enter = nichts: "
) else (
    set /p "MODE=f = freigeben / e = doch einfrieren versuchen / Enter = nichts: "
)
if /i "%MODE%"=="f" (
    set /a SFAIL=0
    call :unneutralize %PKG%
    if !SFAIL! EQU 0 call :unlog stillgelegt.log %PKG%
    goto :single_loop
)
if defined LOCKED set "MODE="
if /i not "%MODE%"=="e" (
    echo Nichts geaendert.
    goto :single_loop
)
call :prep
adb %DEVARG% shell pm disable-user --user 0 %PKG% >nul 2>nul
call :isoff %PKG%
if not defined OFF (
    echo [x] Einfrieren klappt weiterhin nicht - bleibt stillgelegt.
    goto :single_loop
)
REM Eingefroren ist staerker: die Stilllegung aufheben, damit nichts haengen bleibt
set /a SFAIL=0
call :unneutralize %PKG% quiet
call :unlog stillgelegt.log %PKG%
echo [=] %PKG%
echo %PKG%>>"%~dp0eingefroren.log"
goto :single_loop

:unlog
REM Entfernt ein Paket aus einem Log, wenn es in Menue 7 bewusst zurueckgeholt wurde -
REM sonst meldet Menue 8 es faelschlich als "wieder aktiv".
if not exist "%~dp0%~1" exit /b 0
del "%~dp0opdb_tmp.txt" >nul 2>nul
for /f "usebackq delims=" %%r in ("%~dp0%~1") do if /i not "%%r"=="%~2" >>"%~dp0opdb_tmp.txt" echo %%r
del "%~dp0%~1" >nul 2>nul
if exist "%~dp0opdb_tmp.txt" move /y "%~dp0opdb_tmp.txt" "%~dp0%~1" >nul
exit /b 0

:offerremove
REM Fallback, wenn OnePlus "pm disable-user" ignoriert (Antwort "new state: default").
REM 1. "pm uninstall -k --user 0" entfernt eine System-App nur fuer den Nutzer: Systemkopie und
REM    Daten bleiben, "pm install-existing" holt sie zurueck. Derselbe Weg wie bei Canta.
REM    Selbst installierte Apps haben keine Systemkopie, Android wuerde sie ganz loeschen.
REM    Fuer sie gibt es deshalb nur Stilllegen (:offer_own).
REM 2. Lehnt das Telefon auch das ab ("only root can delete system app for a particular
REM    user", neuere OxygenOS), bleibt ohne Root nur Stilllegen (:neutralize).
REM Nicht moeglich ueber adb: pm disable-until-used, pm hide, einzelne Komponenten
REM abschalten - Android verweigert das dem Shell-Nutzer grundsaetzlich.
call :issystem %~1
echo.
if not defined SYSAPP goto :offer_own
echo     OnePlus laesst dieses Paket nicht einfrieren. Auswege ohne Root:
echo       u = fuer den Nutzer ENTFERNEN - wie Canta (empfohlen)
echo           Systemkopie und App-Daten bleiben, ein Werksreset bringt es zurueck
echo       s = STILLLEGEN - pausieren, beenden, Hintergrund verbieten
echo           schwaecher als Einfrieren: das System kann die App kurz starten
echo       rueckgaengig: Menue 4 oder hier in Menue 7 mit f
set "RM="
set /p "RM=    u = entfernen / s = stilllegen / Enter = nichts: "
if /i "%RM%"=="s" (
    call :neutralize %~1
    exit /b 0
)
if /i not "%RM%"=="u" (
    echo     Nichts geaendert.
    exit /b 0
)
set "RRAW="
for /f "delims=" %%r in ('adb %DEVARG% shell pm uninstall -k --user 0 %~1 2^>^&1') do if not defined RRAW set "RRAW=%%r"
call :pkgstate %~1
if "%STATE%"=="entfernt" (
    echo [-] %~1 entfernt
    echo %~1>>"%~dp0entfernt.log"
    exit /b 0
)
echo [x] Entfernen hat nicht geklappt. Telefon meldet: !RRAW!
echo.
echo     Letzter Ausweg ohne Root: STILLLEGEN. Die App laesst sich dann nicht mehr
echo     oeffnen und darf nicht im Hintergrund laufen; das System kann sie aber kurz
echo     starten. Staerker: die Android-App dieses Projekts kann sie als
echo     Geraeteinhaber verstecken ^(siehe android\README.md^).
:offer_suspend
set "RM="
set /p "RM=    s = stilllegen / Enter = nichts: "
if /i "%RM%"=="s" (
    call :neutralize %~1
    exit /b 0
)
echo     Nichts geaendert.
exit /b 0

:offer_own
echo     Dieses Paket laesst sich nicht einfrieren. Es gehoert nicht zum System, sondern wurde
echo     selbst installiert: Entfernen wuerde es ganz loeschen, zurueckholen ginge hier nicht.
echo     Wer es loswerden will, deinstalliert es wie gewohnt auf dem Telefon.
echo       s = STILLLEGEN - pausieren, beenden, Hintergrund verbieten
echo           schwaecher als Einfrieren: das System kann die App kurz starten
echo       rueckgaengig: Menue 4 oder hier in Menue 7 mit f
goto :offer_suspend

:issystem
REM Setzt SYSAPP, wenn das Paket zum System gehoert (auch wenn es per Store aktualisiert wurde)
set "SYSAPP="
for /f "delims=" %%r in ('adb %DEVARG% shell pm list packages -s %~1') do if /i "%%r"=="package:%~1" set "SYSAPP=1"
exit /b 0

:neutralize
REM Stilllegen: pm suspend + Beenden + Hintergrund-Ops auf ignore (nur je Paket, nie je
REM UID - viele Hersteller-Apps teilen sich die System-UID) + Standby-Stufe restricted.
REM Erfolg zaehlt nur, wenn dumpsys danach "suspended=true" meldet.
set "SRAW="
for /f "delims=" %%r in ('adb %DEVARG% shell pm suspend --user 0 %~1 2^>^&1') do if not defined SRAW set "SRAW=%%r"
call :issuspended %~1
if not defined SUSP (
    echo [x] Stilllegen hat nicht geklappt. Telefon meldet: !SRAW!
    exit /b 0
)
adb %DEVARG% shell am force-stop --user 0 %~1 >nul 2>nul
adb %DEVARG% shell cmd appops set %~1 RUN_ANY_IN_BACKGROUND ignore >nul 2>nul
adb %DEVARG% shell cmd appops set %~1 RUN_IN_BACKGROUND ignore >nul 2>nul
adb %DEVARG% shell am set-standby-bucket --user 0 %~1 restricted >nul 2>nul
echo [s] %~1 stillgelegt
echo %~1>>"%~dp0stillgelegt.log"
exit /b 0

:unneutralize
REM Hebt :neutralize auf. %2 = quiet: keine Ausgabe (nach erfolgreichem Einfrieren).
REM Erfolg zaehlt nur, wenn die App danach nicht mehr pausiert ist. Das Log raeumt der Aufrufer
REM auf (Menue 4 liest stillgelegt.log gerade, waehrend es diese Marke aufruft).
call :issuspended %~1
if defined SUSP adb %DEVARG% shell pm unsuspend --user 0 %~1 >nul 2>nul
REM "allow", nicht "default" - Grund siehe :setop
adb %DEVARG% shell cmd appops set %~1 RUN_ANY_IN_BACKGROUND allow >nul 2>nul
adb %DEVARG% shell cmd appops set %~1 RUN_IN_BACKGROUND allow >nul 2>nul
adb %DEVARG% shell am set-standby-bucket --user 0 %~1 active >nul 2>nul
call :issuspended %~1
if defined SUSP (
    echo   [x] %~1 laesst sich nicht freigeben
    set /a SFAIL+=1
    exit /b 0
)
if /i "%~2"=="quiet" exit /b 0
echo   [+] %~1 freigegeben
set /a OK+=1
exit /b 0

:issuspended
REM Setzt SUSP, wenn das Paket fuer Nutzer 0 pausiert ist. "pm list packages" kennt dafuer
REM keinen Filter; dumpsys meldet je Nutzer "User 0: ... suspended=true ...".
REM Erst in eine Datei sammeln: "=" laesst sich in Batch nicht als Suchtext ersetzen. Dann mit
REM find.exe (nicht findstr: "/c:" mit Leerzeichen ist unzuverlaessig) die Zeile von Nutzer 0
REM heraussuchen und darin "suspended=true". Voller Pfad, falls ein Unix-find im PATH liegt.
set "SUSP="
del "%~dp0opdb_ds.txt" >nul 2>nul
for /f "delims=" %%r in ('adb %DEVARG% shell dumpsys package %~1') do >>"%~dp0opdb_ds.txt" echo %%r
if not exist "%~dp0opdb_ds.txt" exit /b 0
"%SystemRoot%\System32\find.exe" "User 0:" < "%~dp0opdb_ds.txt" | "%SystemRoot%\System32\find.exe" "suspended=true" >nul 2>nul
if not errorlevel 1 set "SUSP=1"
del "%~dp0opdb_ds.txt" >nul 2>nul
exit /b 0

:restorepkg
REM Holt ein fuer den Nutzer entferntes Paket zurueck (nur wenn es wirklich entfernt ist)
call :pkgstate %~1
if not "%STATE%"=="entfernt" exit /b 0
adb %DEVARG% shell pm install-existing --user 0 %~1 >nul 2>nul
call :pkgstate %~1
if "%STATE%"=="entfernt" (
    echo   [x] %~1 konnte nicht zurueckgeholt werden
    set /a RFAIL+=1
    exit /b 0
)
echo   [+] %~1 wieder da
set /a OK+=1
exit /b 0

:single_search
set "FILTER=%PKG:~1%"
echo.
echo Gefundene Pakete ([aus] = eingefroren):
set /a HITS=0
del "%~dp0opdb_sd.txt" >nul 2>nul
for /f "delims=" %%r in ('adb %DEVARG% shell pm list packages -d !FILTER!') do >>"%~dp0opdb_sd.txt" echo %%r
for /f "tokens=2 delims=:" %%r in ('adb %DEVARG% shell pm list packages !FILTER!') do (
    set /a HITS+=1
    set "MARK="
    if exist "%~dp0opdb_sd.txt" for /f "usebackq delims=" %%d in ("%~dp0opdb_sd.txt") do if /i "%%d"=="package:%%r" set "MARK=[aus]"
    echo   %%r  !MARK!
)
del "%~dp0opdb_sd.txt" >nul 2>nul
echo   (!HITS! Treffer)
goto :single_loop

:pkgstate
REM setzt STATE auf fehlt / entfernt / aktiv / eingefroren / stillgelegt (direkt am Geraet abgefragt)
set "STATE=fehlt"
for /f "delims=" %%r in ('adb %DEVARG% shell pm list packages %~1') do (
    if /i "%%r"=="package:%~1" set "STATE=aktiv"
)
if not "%STATE%"=="fehlt" goto :pkgstate_on
REM "-u" listet auch Pakete, die fuer den Nutzer entfernt wurden
for /f "delims=" %%r in ('adb %DEVARG% shell pm list packages -u %~1') do (
    if /i "%%r"=="package:%~1" set "STATE=entfernt"
)
exit /b 0
:pkgstate_on
call :isoff %~1
if defined OFF set "STATE=eingefroren"
if defined OFF exit /b 0
call :issuspended %~1
if defined SUSP set "STATE=stillgelegt"
exit /b 0

:askmode
REM %1 = Gruppenname, %2 = k (Option "keins" anbieten) oder nok
REM setzt SELMODE auf a / w / k, leer = Abbruch
set "SELMODE="
echo.
echo %~1:
echo     a = alle einfrieren
echo     w = selbst auswaehlen (jedes Paket einzeln j/n)
if /i "%~2"=="k" echo     k = keins aus dieser Gruppe
echo     Enter = abbrechen
set "ANS="
set /p "ANS=Auswahl: "
if /i "%ANS%"=="a" set "SELMODE=a"
if /i "%ANS%"=="w" set "SELMODE=w"
if /i "%~2"=="k" if /i "%ANS%"=="k" set "SELMODE=k"
if not defined SELMODE echo Abgebrochen, nichts geaendert.
if not defined SELMODE pause
exit /b 0

:pick
REM je nach SELMODE: a = einfrieren, k = auslassen, w = nachfragen
if /i "%SELMODE%"=="k" exit /b 0
if /i "%SELMODE%"=="a" (
    call :freeze %~1
    exit /b 0
)
set "FOUND="
for /f "usebackq delims=" %%r in ("%~dp0opdb_pk.txt") do if /i "%%r"=="package:%~1" set "FOUND=1"
if not defined FOUND (
    set /a SKIP+=1
    exit /b 0
)
set "FOUND="
for /f "usebackq delims=" %%r in ("%~dp0opdb_pd.txt") do if /i "%%r"=="package:%~1" set "FOUND=1"
if defined FOUND (
    echo   [-] %~1   schon aus
    exit /b 0
)
:pick_ask
set "ANS="
set /p "ANS=  %~1  einfrieren? (j/n, a=Rest der Gruppe alle, k=Rest keins): "
if /i "%ANS%"=="j" (
    call :freeze %~1
    exit /b 0
)
if /i "%ANS%"=="n" (
    set /a NO+=1
    exit /b 0
)
if /i "%ANS%"=="a" (
    set "SELMODE=a"
    call :freeze %~1
    exit /b 0
)
if /i "%ANS%"=="k" (
    set "SELMODE=k"
    set /a NO+=1
    exit /b 0
)
goto :pick_ask

:dump
REM Ausgabe ueber for /f einsammeln: "adb ... > datei" verliert unter Umstaenden
REM die Ausgabe, und zwei Umleitungen hintereinander verschlucken den zweiten Befehl.
del "%~dp0opdb_pk.txt" "%~dp0opdb_pd.txt" "%~dp0opdb_pu.txt" >nul 2>nul
for /f "delims=" %%r in ('adb %DEVARG% shell pm list packages') do >>"%~dp0opdb_pk.txt" echo %%r
set "ANDROIDOK="
for /f "usebackq delims=" %%r in ("%~dp0opdb_pk.txt") do if /i "%%r"=="package:android" set "ANDROIDOK=1"
if not defined ANDROIDOK (
    echo [!] Das Telefon antwortet nicht oder der Ordner ist schreibgeschuetzt.
    echo     - Bildschirm entsperrt? Kabel fest? Skript aus der ZIP entpackt?
    echo.
    pause
    exit /b 1
)
for /f "delims=" %%r in ('adb %DEVARG% shell pm list packages -d') do >>"%~dp0opdb_pd.txt" echo %%r
REM Ohne eingefrorene Pakete bleibt die Liste leer - Datei trotzdem anlegen, sonst "Datei nicht gefunden"
if not exist "%~dp0opdb_pd.txt" type nul >"%~dp0opdb_pd.txt"
REM Inklusive fuer den Nutzer entfernter Pakete (fuer die Anzeige "[entfernt]" in Menue 1)
for /f "delims=" %%r in ('adb %DEVARG% shell pm list packages -u') do >>"%~dp0opdb_pu.txt" echo %%r
if not exist "%~dp0opdb_pu.txt" type nul >"%~dp0opdb_pu.txt"
exit /b 0

:tag
set "FOUND="
for /f "usebackq delims=" %%r in ("%~dp0opdb_pk.txt") do if /i "%%r"=="package:%~1" set "FOUND=1"
if defined FOUND goto :tag_on
for /f "usebackq delims=" %%r in ("%~dp0opdb_pu.txt") do if /i "%%r"=="package:%~1" set "FOUND=1"
if defined FOUND (
    echo   %~1  [entfernt]
) else (
    echo   %~1  [nicht auf dem Geraet]
)
exit /b 0
:tag_on
set "FOUND="
for /f "usebackq delims=" %%r in ("%~dp0opdb_pd.txt") do if /i "%%r"=="package:%~1" set "FOUND=1"
if defined FOUND (
    echo   %~1  [gesperrt/aus]
    exit /b 0
)
REM Stilllegen sieht man nur per dumpsys - deshalb nur fuer Pakete aus stillgelegt.log nachfragen
set "SUSP="
set "INLOG="
if exist "%~dp0stillgelegt.log" for /f "usebackq delims=" %%r in ("%~dp0stillgelegt.log") do if /i "%%r"=="%~1" set "INLOG=1"
if defined INLOG call :issuspended %~1
if defined SUSP (
    echo   %~1  [stillgelegt]
) else (
    echo   %~1  [aktiv]
)
exit /b 0

:freeze
set "FOUND="
for /f "usebackq delims=" %%r in ("%~dp0opdb_pk.txt") do if /i "%%r"=="package:%~1" set "FOUND=1"
if not defined FOUND (
    set /a SKIP+=1
    exit /b 0
)
adb %DEVARG% shell pm disable-user --user 0 %~1 >nul 2>nul
call :isoff %~1
if not defined OFF (
    call :prep
    adb %DEVARG% shell pm disable-user --user 0 %~1 >nul 2>nul
    call :isoff %~1
)
if defined OFF (
    echo   [=] %~1
    echo %~1>>"%~dp0eingefroren.log"
    set /a OK+=1
) else (
    echo   [X] %~1   laesst sich nicht einfrieren - Menue 7 bietet "entfernen" / "stilllegen" an
    set /a FAIL+=1
)
exit /b 0

:isoff
REM Status ueber "pm list packages -d" pruefen statt die Ausgabe von disable-user zu parsen
set "OFF="
for /f "delims=" %%r in ('adb %DEVARG% shell pm list packages -d') do (
    if /i "%%r"=="package:%~1" set "OFF=1"
)
exit /b 0

:thaw
call :isoff %~1
if not defined OFF exit /b 0
adb %DEVARG% shell pm enable --user 0 %~1 >nul 2>nul
call :isoff %~1
if defined OFF exit /b 0
echo   [+] %~1
set /a OK+=1
exit /b 0

:setop
REM %1 Paket, %2 Op, %3 ignore/allow. Prueft danach, ob der Wert wirklich gesetzt ist.
REM Zuruecksetzen heisst "allow", nicht "default": Ab Werk sind alle drei Ops erlaubt. "default"
REM speichert Android dagegen als eigenen Wert, und der gilt im Hintergrund als eingeschraenkt.
call :haspkg %~1
if not defined FOUND (
    set /a SKIP+=1
    exit /b 0
)
if /i "%~3"=="ignore" call :isfrozen %~1
if /i "%~3"=="ignore" if defined FROZEN (
    echo   [-]  %~1 %~2  eingefroren - Sperre unnoetig
    set /a FROZ+=1
    exit /b 0
)
if /i "%~3"=="ignore" call :sharesuid %~1
REM Bis v0.9.8 konnte die Sperre auf einer geteilten UID landen - dann hier zuruecknehmen
if /i "%~3"=="ignore" if defined SHARED adb %DEVARG% shell cmd appops set --uid %~1 %~2 allow >nul 2>nul
adb %DEVARG% shell cmd appops set %~1 %~2 %~3 >nul 2>nul
if /i "%~3"=="allow" adb %DEVARG% shell cmd appops set --uid %~1 %~2 allow >nul 2>nul
call :readop %~1 %~2
if /i "%~3"=="ignore" if not "%OPSTATE%"=="ignore" if not defined SHARED (
    REM Manche Systeme werten nur den Modus der UID aus - dann dort setzen. Nur wenn das Paket
    REM seine UID allein hat: sonst traefe die Sperre auch die anderen Pakete dieser UID.
    adb %DEVARG% shell cmd appops set --uid %~1 %~2 ignore >nul 2>nul
    call :readop %~1 %~2
)
set "OPGOOD="
if /i "%~3"=="ignore" if "%OPSTATE%"=="ignore" set "OPGOOD=1"
if /i "%~3"=="allow" if not "%OPSTATE%"=="ignore" set "OPGOOD=1"
if defined OPGOOD (
    echo   [op] %~1 %~2 = %~3
    set /a OK+=1
) else (
    echo   [X]  %~1 %~2  vom Telefon abgelehnt
    echo        Telefon meldet:!OPRAW!
    if /i "%~3"=="ignore" if defined SHARED echo        UID mit anderen Paketen geteilt - fuer die ganze UID wird nicht gesperrt
    set /a FAIL+=1
)
exit /b 0

:sharesuid
REM Setzt SHARED, wenn sich das Paket seine UID mit anderen teilt oder unter einer System-UID
REM laeuft (kleiner als 10000). Antwortet das Telefon nicht wie erwartet, gilt sie als geteilt.
REM "--user 0": sonst nennt pm bei Arbeitsprofil oder App-Klon mehrere UIDs je Paket.
if /i "%SHAREDOF%"=="%~1" exit /b 0
set "SHAREDOF=%~1"
set "SHARED=1"
set "PUID="
for /f "tokens=1,2" %%r in ('adb %DEVARG% shell pm list packages --user 0 -U %~1') do if /i "%%r"=="package:%~1" set "PUID=%%s"
if not defined PUID exit /b 0
set "PUID=%PUID:uid:=%"
if %PUID% LSS 10000 exit /b 0
set /a UCNT=0
for /f "tokens=1 delims=:" %%r in ('adb %DEVARG% shell pm list packages --user 0 --uid %PUID%') do if "%%r"=="package" set /a UCNT+=1
if %UCNT% EQU 1 set "SHARED="
exit /b 0

:prep
REM OnePlus verweigert ohne diesen Trick das Deaktivieren ("not allowed to disable").
REM Nur bei Bedarf: nie fuer die Uebersicht, und nur wenn ein Einfrieren scheitert.
if defined PREPDONE exit /b 0
set "PREPDONE=1"
adb %DEVARG% shell pm disable-user --user 0 com.android.shell >nul 2>nul
adb %DEVARG% shell pm enable --user 0 com.android.shell >nul 2>nul
exit /b 0

:confirm
echo.
set "GO="
set /p "GO=Weiter? (j/n): "
if /i "%GO%"=="j" exit /b 0
echo Abgebrochen.
exit /b 0

:cleanup
del "%~dp0opdb_pk.txt" "%~dp0opdb_pd.txt" "%~dp0opdb_pu.txt" "%~dp0opdb_ds.txt" >nul 2>nul
exit /b 0

:done
call :cleanup
echo.
echo Empfehlung: Telefon einmal neu starten.
echo Danach USB-Debugging in den Entwickleroptionen wieder ausschalten.
echo.
pause
goto :menu

:no_adb
echo [!] adb nicht gefunden.
echo     Platform-Tools entpacken, Ordner "platform-tools" neben diese .bat legen.
echo     https://developer.android.com/tools/releases/platform-tools
echo     Tipp: Erst die ZIP entpacken, dann die .bat im entpackten Ordner starten.
echo.
pause
exit /b 1

:no_device
echo [!] Kein Telefon im Debug-Modus verbunden.
echo     Kabel dran, USB-Debugging an, Popup am Telefon "Immer zulassen" + OK.
echo.
pause
exit /b 1

:unauthorized
echo [!] Telefon ist angeschlossen, aber noch nicht freigegeben.
echo     Auf dem Bildschirm: "USB-Debugging zulassen?" - Haken "Immer zulassen" + OK.
echo     Danach das Skript neu starten.
echo.
pause
exit /b 1
