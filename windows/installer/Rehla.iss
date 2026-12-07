; Rehla for Windows installer (Inno Setup 6).
; Built in CI: iscc /DAppVersion=0.1.N /DArch=x64|ARM64 /DSourceDir=<publish dir> Rehla.iss

#ifndef AppVersion
  #define AppVersion "0.1.0"
#endif
#ifndef Arch
  #define Arch "x64"
#endif
#ifndef SourceDir
  #define SourceDir "..\..\out\Rehla"
#endif

[Setup]
AppId={{6B1F3C2A-8E4D-4C6B-9A57-2D0E5F8B7A41}
AppName=Rehla
AppVersion={#AppVersion}
AppVerName=Rehla {#AppVersion}
AppPublisher=Rehla
VersionInfoVersion={#AppVersion}
DefaultDirName={localappdata}\Programs\Rehla
DefaultGroupName=Rehla
DisableProgramGroupPage=yes
DisableDirPage=yes
PrivilegesRequired=lowest
PrivilegesRequiredOverridesAllowed=dialog
OutputDir=..\..\dist
OutputBaseFilename=Rehla-Setup-{#Arch}
SetupIconFile=..\src\Rehla.Windows\Assets\rehla.ico
UninstallDisplayIcon={app}\Rehla.exe
UninstallDisplayName=Rehla
Compression=lzma2/ultra64
SolidCompression=yes
WizardStyle=modern
MinVersion=10.0.17763
CloseApplications=yes
#if Arch == "ARM64"
ArchitecturesAllowed=arm64
ArchitecturesInstallIn64BitMode=arm64
#else
ArchitecturesAllowed=x64compatible
ArchitecturesInstallIn64BitMode=x64compatible
#endif

[Languages]
Name: "english"; MessagesFile: "compiler:Default.isl"

[Tasks]
Name: "desktopicon"; Description: "{cm:CreateDesktopIcon}"; GroupDescription: "{cm:AdditionalIcons}"

[Files]
Source: "{#SourceDir}\*"; DestDir: "{app}"; Flags: ignoreversion recursesubdirs createallsubdirs

[Icons]
Name: "{autoprograms}\Rehla"; Filename: "{app}\Rehla.exe"
Name: "{autodesktop}\Rehla"; Filename: "{app}\Rehla.exe"; Tasks: desktopicon

[Run]
Filename: "{app}\Rehla.exe"; Description: "{cm:LaunchProgram,Rehla}"; Flags: nowait postinstall skipifsilent

