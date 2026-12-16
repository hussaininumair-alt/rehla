# Rehla for iPhone

A native SwiftUI app, built with [xtool](https://github.com/xtool-org/xtool) so no Mac is needed.
This is **Phase 0**: a test screen in Rehla's design that checks fonts, the Surah list,
the online reciter catalogue and audio playback on a real iPhone.

## Put it on your iPhone from a Windows PC

You need: a Windows 10/11 PC, an iPhone with its USB cable, and an Apple ID.
Steps 1–6 are one-time setup.

### 1. Install WSL (Linux inside Windows)
Open **PowerShell as administrator** and run:

```
wsl --install
```

Restart when asked, then open **Ubuntu** from the Start menu and create a username and password.

### 2. Let WSL see your iPhone over USB
In **PowerShell as administrator**:

```
winget install usbipd
```

Plug in the iPhone, unlock it and tap **Trust** on the phone. Then:

```
usbipd list
```

Find the line for your iPhone (it says "Apple Mobile Device"), note its BUSID (like `2-3`), and run:

```
usbipd bind --busid 2-3
usbipd attach --wsl --busid 2-3
```

You need to run the `attach` line again each time you plug the phone back in.
If xtool later says `AFCClient.Error.muxError`, see the workaround linked in xtool's
[Linux/Windows install guide](https://xtool.sh/documentation/xtooldocs/installation-linux).

### 3. Install Swift and the iPhone USB tools (in Ubuntu)
Install the Swift toolchain by following <https://swift.org/install/linux> (choose Ubuntu).
Then:

```
sudo apt-get update
sudo apt-get install -y usbmuxd libimobiledevice-utils
ideviceinfo | head
```

The last command should print your iPhone's name.

### 4. Download Xcode (once, for Apple's iPhone files)
In your **browser**, sign in at <https://developer.apple.com/download/all/?q=Xcode> with your Apple ID
and download the Xcode version named in xtool's install guide. It's a large `.xip` file.
In Ubuntu, your Windows Downloads folder is at `/mnt/c/Users/<your Windows name>/Downloads`.

### 5. Install xtool (in Ubuntu)

```
curl -fL "https://github.com/xtool-org/xtool/releases/latest/download/xtool-$(uname -m).AppImage" -o xtool
chmod +x xtool
sudo mv xtool /usr/local/bin/
xtool --help
```

If it complains about FUSE, run `sudo apt-get install -y libfuse2t64` and try again.

### 6. Set up xtool

```
xtool setup
```

- Choose **Password** if you have a free Apple ID, or **API Key** if you have the paid
  Apple Developer Program. xtool sends your credentials only to Apple.
- When asked for `Path to Xcode.xip`, paste the path from step 4, for example
  `/mnt/c/Users/Yusuf/Downloads/Xcode_27.1.xip`.

### 7. Build and install Rehla

Get this repository into Ubuntu (for example with `git clone`), then:

```
cd rehla/ios
xtool dev
```

The first build takes a while. When it finishes, Rehla appears on your iPhone.

### 8. Allow it on the iPhone (first time only)
- **Settings → Privacy & Security → Developer Mode**: turn it on and restart the phone.
- **Settings → General → VPN & Device Management**: tap your Apple ID and choose **Trust**.

With a free Apple ID, the app stops opening after 7 days. Run `xtool dev` again to refresh it.

## What the test screen checks
- **Rehla fonts**: the Quran and Manrope fonts are bundled and load.
- **Surah list**: all 114 Surahs load from the app.
- **Reciters online**: the reciter catalogue loads from MP3Quran.net.
- **Audio playback**: tap **Play** to stream Al-Fatihah by Mishary Alafasi. Lock the phone; it should keep playing.

## Licences
Fonts: Amiri Quran and Manrope, SIL Open Font Licence (see `Licenses/`).
Audio and reciter catalogue: MP3Quran.net.
