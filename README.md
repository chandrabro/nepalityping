# नेपाली टाइपर – Nepali Typer (Android, offline)

Type Nepali with English letters, like Google Input Tools – no internet needed.
`mero ghar butwal ho.` → `मेरो घर बुटवल हो।`

## What's inside
- **Nepali keyboard (works in every app)** – WhatsApp, Messenger, Facebook, Gmail, etc.
  - Type Roman letters → Nepali suggestions appear above the keys
  - **Space** = pick the first (red) suggestion · **tap** a suggestion to choose another
  - The grey word on the left keeps your English word as typed
  - `.` becomes `।` · **ने / EN** key switches Nepali ↔ English
  - Long-press **ने** or **space** to switch to another keyboard
  - It learns: the word you tap is shown first next time
- **App screen** – setup buttons, a notepad, Copy / Share, and a Nepali-digits (१२३) option

## Build the APK (choose one)

### A) Android Studio (on a computer)
1. Install Android Studio → **Open** this `NepaliTyper` folder.
2. Wait for "Gradle sync" to finish.
3. Menu **Build → Build App Bundle(s) / APK(s) → Build APK(s)**.
4. APK is at `app/build/outputs/apk/debug/app-debug.apk` – copy it to your phone and install.

### B) GitHub (no computer software needed)
1. Create a new repository on github.com and upload all files from this folder
   (including the hidden `.github` folder).
2. Open the **Actions** tab → "Build APK" runs automatically (~5 min).
3. Open the finished run → download **NepaliTyper-apk** → unzip → install `app-debug.apk`.

## After installing
1. Open **नेपाली टाइपर** → tap **1. Enable keyboard** → turn on "Nepali Typer keyboard".
   (Android shows a standard warning that keyboards can read typed text – this app has
   no internet permission at all, so nothing can leave your phone.)
2. Tap **2. Choose keyboard** → select Nepali Typer.

## Typing guide
| Type | Get |
|---|---|
| mero ghar | मेरो घर |
| ramro chha / xa | राम्रो छ |
| aa ii uu | आ ई ऊ |
| T Th D Dh N Sh (capital, mid-word) | ट ठ ड ढ ण ष |
| chh / x · ksh · gy | छ · क्ष · ज्ञ |
| gaau~ | गाउँ (`~` = chandrabindu) |

## Add more words
Open `app/src/main/assets/words.txt` and add one Nepali word per line (more common words
higher up), or `roman=नेपाली` for a fixed spelling, e.g. `ktm=काठमाडौं`.
