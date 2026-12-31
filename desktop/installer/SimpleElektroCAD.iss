; Setup EXE (Inno Setup 6) around the launcher desktop/build/launch4j/SimpleElektroCAD.exe.
; Java is not bundled: without Java 17+ the setup offers the free download (Adoptium Temurin).
; Built on the Windows runner: iscc /DAppVersion=1.2.3 /DOutDir=..\..\out SimpleElektroCAD.iss
#ifndef AppVersion
  #define AppVersion "1.0.0"
#endif
#ifndef OutDir
  #define OutDir "."
#endif
#define JavaUrl "https://adoptium.net/temurin/releases/?os=windows&arch=x64&package=jre&version=21"

[Setup]
AppId={{6B1D4F0E-5C43-4B9E-9A77-2F3E8C1D7A52}
AppName=Simple ElektroCAD
AppVersion={#AppVersion}
AppPublisher=Simple ElektroCAD
DefaultDirName={autopf}\Simple ElektroCAD
DefaultGroupName=Simple ElektroCAD
PrivilegesRequiredOverridesAllowed=dialog
ArchitecturesAllowed=x64compatible
ArchitecturesInstallIn64BitMode=x64compatible
OutputDir={#OutDir}
OutputBaseFilename=SimpleElektroCAD-Setup-{#AppVersion}
SetupIconFile=app.ico
UninstallDisplayIcon={app}\SimpleElektroCAD.exe
Compression=lzma2
SolidCompression=yes
WizardStyle=modern

[Languages]
Name: "nl"; MessagesFile: "compiler:Languages\Dutch.isl"
Name: "en"; MessagesFile: "compiler:Default.isl"

[Tasks]
Name: "desktopicon"; Description: "{cm:CreateDesktopIcon}"; GroupDescription: "{cm:AdditionalIcons}"

[Files]
Source: "..\build\launch4j\SimpleElektroCAD.exe"; DestDir: "{app}"; Flags: ignoreversion

[Icons]
Name: "{group}\Simple ElektroCAD"; Filename: "{app}\SimpleElektroCAD.exe"
Name: "{group}\Java downloaden (Adoptium)"; Filename: "{#JavaUrl}"
Name: "{autodesktop}\Simple ElektroCAD"; Filename: "{app}\SimpleElektroCAD.exe"; Tasks: desktopicon

[Run]
Filename: "{app}\SimpleElektroCAD.exe"; Description: "{cm:LaunchProgram,Simple ElektroCAD}"; Flags: nowait postinstall skipifsilent; Check: HasJava

[Code]
var JavaFound: Integer;

{ major version of a key name such as "17", "21.0.5", "1.8" }
function Major(S: String): Integer;
var P: Integer;
begin
  if Copy(S, 1, 2) = '1.' then S := Copy(S, 3, Length(S));
  P := Pos('.', S);
  if P > 0 then S := Copy(S, 1, P - 1);
  P := Pos('+', S);
  if P > 0 then S := Copy(S, 1, P - 1);
  Result := StrToIntDef(S, 0);
end;

function KeyHasJava(Root: Integer; Key: String): Boolean;
var Names: TArrayOfString; I: Integer;
begin
  Result := False;
  if RegGetSubkeyNames(Root, Key, Names) then
    for I := 0 to GetArrayLength(Names) - 1 do
      if Major(Names[I]) >= 17 then Result := True;
end;

function HasJava(): Boolean;
var Keys: array[0..5] of String; I, ResultCode: Integer;
begin
  if JavaFound = 0 then begin
    JavaFound := 2;
    Keys[0] := 'SOFTWARE\JavaSoft\JDK';
    Keys[1] := 'SOFTWARE\JavaSoft\JRE';
    Keys[2] := 'SOFTWARE\Eclipse Adoptium\JRE';
    Keys[3] := 'SOFTWARE\Eclipse Adoptium\JDK';
    Keys[4] := 'SOFTWARE\Microsoft\JDK';
    Keys[5] := 'SOFTWARE\Azul Systems\Zulu';
    for I := 0 to 5 do
      if KeyHasJava(HKLM64, Keys[I]) or KeyHasJava(HKCU, Keys[I]) then JavaFound := 1;
    { java on the PATH (zip installs): "java -version" exits 0; the launcher checks the version itself }
    if (JavaFound = 2) and (GetEnv('JAVA_HOME') <> '') and FileExists(AddBackslash(GetEnv('JAVA_HOME')) + 'bin\javaw.exe') then
      JavaFound := 1;
    if (JavaFound = 2) and Exec('cmd.exe', '/c java -version', '', SW_HIDE, ewWaitUntilTerminated, ResultCode) and (ResultCode = 0) then
      JavaFound := 1;
  end;
  Result := JavaFound = 1;
end;

procedure CurStepChanged(CurStep: TSetupStep);
var ErrorCode: Integer;
begin
  if (CurStep = ssPostInstall) and not HasJava() and not WizardSilent() then
    if MsgBox('Simple ElektroCAD heeft Java 17 of nieuwer nodig (gratis).' + #13#10 +
              'Java is niet gevonden. Nu de downloadpagina openen?' + #13#10#13#10 +
              'Kies daar "JRE" en het .msi-bestand; daarna start Simple ElektroCAD gewoon.',
              mbConfirmation, MB_YESNO) = IDYES then
      ShellExec('open', '{#JavaUrl}', '', '', SW_SHOWNORMAL, ewNoWait, ErrorCode);
end;
