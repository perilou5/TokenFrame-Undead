# Installing Art Frame on a TokenFrame

A step-by-step guide to replacing the dead TokenFrame app with Art Frame and showing NFTs from your own wallets. Allow 30 to 45 minutes. You only take the frame off the wall once: later updates install over Wi-Fi.

These steps were written for TokenFrame displays. Other Android-based frames and TVs (Android 5.0 or newer) work much the same way, though their menus may differ.

**Contents**

1. [What you need](#1-what-you-need)
2. [Get ready on your computer](#2-get-ready-on-your-computer)
3. [Get past the old TokenFrame app](#3-get-past-the-old-tokenframe-app)
4. [Install Art Frame](#4-install-art-frame)
5. [Connect your phone or computer](#5-connect-your-phone-or-computer)
6. [Add your art](#6-add-your-art)
7. [Make slideshows and adjust the display](#7-make-slideshows-and-adjust-the-display)
8. [Test it, then hang the frame](#8-test-it-then-hang-the-frame)
9. [Everyday use](#9-everyday-use)
10. [Updating Art Frame](#10-updating-art-frame)
11. [Troubleshooting](#11-troubleshooting)
12. [Going back to TokenFrame](#12-going-back-to-tokenframe)
13. [Privacy and safety](#13-privacy-and-safety)

---

## 1. What you need

- **A wired USB mouse.** The frame's body can block wireless mice. A USB keyboard makes things easier but is optional.
- **A USB stick**, for copying the app to the frame. Most sticks work as they come.
- **A USB hub**, only if your frame has a single USB port and you want the mouse and stick plugged in together.
- **A USB extension cable** (optional, recommended). Left plugged in behind the frame, it lets you click the frame's screen later without taking it down.
- **Your home Wi-Fi name and password.**
- **A computer or phone** on the same Wi-Fi, with a web browser.
- **A free Alchemy API key**, which the frame uses to look up what your wallets hold. See the next section.
- **Your wallet addresses or ENS names** (such as `name.eth`). Public addresses only: you never need a recovery phrase or private key.

## 2. Get ready on your computer

### Download the app

1. Go to this project's [Releases](../../releases) page.
2. Under the newest release, download **ArtFrame.apk**.
3. Copy **ArtFrame.apk** onto the USB stick, at the top level rather than in a folder.

### Get an Alchemy key

1. Sign up at [dashboard.alchemy.com](https://dashboard.alchemy.com). The free plan is plenty.
2. Create an app. Any name works, such as "NFT Frame".
3. Open the app's **Networks** (or Endpoints) page and check that these are turned on: Ethereum, Base, Arbitrum, Optimism, Polygon, Zora, Shape, ApeChain and Abstract. Turn on at least the ones your NFTs are on.
4. Keep the page open. You'll copy the **API key** from it later. Treat the key like a password and don't post it anywhere.

### Optional: build your setup ahead of time

You can pick your art and build slideshows before touching the frame.

1. Download **Art Frame with my wallet.html** from the release, or from the `preview` folder.
2. Open it in Chrome, Edge or Safari on a computer. Opening it inside another app, such as a chat app's preview, won't work.
3. Paste your Alchemy key, add your wallets, pick pieces, and make slideshows.
4. Go to **Backup > Save my setup**. This downloads **Art Frame setup.json**, which you'll load onto the frame in step 6.

The preview remembers your choices in that browser until you click **Forget everything**.

## 3. Get past the old TokenFrame app

1. **Unplug the frame before taking it off the wall.** Lay it face down on something soft, where you can reach the back.
2. Plug the **mouse** into a USB port. If you have an extension cable, plug it into the frame first and the mouse into the cable. Plug in the keyboard too, if you have one.
3. Plug the frame's power in directly, not through a timer switch, and wait about a minute. It shows a startup screen, then the old TokenFrame app.
4. **Open Android's Settings.**
   - With a keyboard: press **Ctrl + Esc**.
   - With a mouse, try these in order: turn the **scroll wheel**; **right-click**, which acts as Back; move the pointer to the **bottom edge** of the screen; **drag down from the top edge**.
   - Still stuck: hold **both mouse buttons for 30 seconds**, then click them together.
5. Go to **Settings > Apps** (sometimes **Apps & notifications**, then **See all apps**) and open **TokenFrame**.
6. Choose **Force stop**, then **Disable** if offered. Don't uninstall it, and don't open it again.
7. Go back to **Settings > Network** (or **Wi-Fi**) and make sure the frame is connected to your home Wi-Fi. Use your main network, not a guest network, so your phone can reach the frame.
8. Optional: note the Android version under **Settings > About**. It helps if you need to ask for help.

If the frame switches itself off at set times, the old app's schedule is still running. Do these steps during its "on" hours.

## 4. Install Art Frame

1. Plug in the **USB stick**. Use a hub if the mouse is using the only port.
2. Open **Settings > Storage**, choose the USB drive, and click **ArtFrame.apk**. If there's no Storage option, open the **Files** app and find the stick there.
3. If Android says it can't install unknown apps from this source, click **Settings**, switch on **Allow from this source**, and go back.
4. Click **Install**, then **Open**.
5. You'll see **Ready for art**, with a web address, a QR code and a 6-digit code.
6. **If the screen is sideways**, click **Turn the screen** until it's upright. Each click turns it a quarter turn.
7. **Make Art Frame start at power-on:** click **More options**, then **Choose what opens at startup**, and select **Art Frame**. If asked, choose **Always**. On some frames this is under **Settings > Apps > Default apps > Home app**.
8. **Check for a touchscreen:** tap the screen. If a menu opens, it's a touchscreen, and later updates need only a tap. Choose **Close menu**.
9. Remove the USB stick. Art Frame doesn't need it.

## 5. Connect your phone or computer

1. If the address isn't showing, click the frame's screen and choose **Connect a phone**.
2. On a phone, scan the QR code with the camera. On a computer, type the address into a browser, for example `http://192.168.1.20:8080`. Always use the number address the frame shows.
3. Enter the **6-digit code** from the frame's screen. Each browser asks once, then remembers you for a year.
4. Bookmark the page, or on a phone use **Share > Add to Home Screen**.

The page only works on your home Wi-Fi.

## 6. Add your art

### From your wallets

1. Tap **Choose from my wallet**.
2. Paste your **Alchemy API key** and tap **Save key**. The frame tests it before saving.
3. Type a wallet address (starting `0x`) or an ENS name, and tap **Add wallet**. Repeat for each wallet.
4. Wait while the frame looks through each network. Search, or filter by collection, to find pieces. Items that look like spam are hidden; a checkbox shows them.
   - **Filter buttons** narrow the list by shape (Portrait, Landscape, Square) and kind (Still, Animated, Video, Live). Pick several at once: Portrait plus Video shows only portrait videos. Shapes are read from the small previews, so the first shape filter takes a moment in a large wallet.
5. Tap the pieces you want, then tap **Hang on the frame**. You can close the page: the frame downloads them by itself, and a note shows its progress.
6. Tap **Done** to return to the main page.

### From a saved setup

If you built a setup in the preview (step 2):

1. Add your Alchemy key first: tap **Choose from my wallet**, save the key, then tap **Done**.
2. Scroll to **Backup**, tap **Load a setup**, and choose **Art Frame setup.json**.
3. The frame downloads your pieces and recreates your titles, slideshows and display settings.

### Other ways

- **Upload pictures or videos** from your phone or computer. JPG, PNG, GIF, WebP, SVG, MP4, WebM, MOV and HTML are supported.
- **Paste a link** to a picture, a video, or a web page such as a live generative piece.
- **From a USB stick:** click the frame's screen and choose **Copy art from USB**.

### Sharpness

The frame hangs the largest version of each piece it can find. Some marketplaces store links to small or cropped copies, so it looks for the full-size original too. After updating from 2.1 or older, it checks the pieces already on the frame in the background and swaps in sharper files where they exist. Your titles, order and slideshows stay.

Some art is small by design, such as pixel art, and stays that size on record. Tap a piece to see its size.

### Tags and filters

Every piece is tagged by itself: **Portrait**, **Landscape** or **Square**, and **Still**, **Animated**, **Video** or **Live**. Use the filter buttons above **On the frame** to narrow the list. If a shape is wrong, change it under **Edit title, artist and shape**.

### Managing pieces

Tap any piece under **On the frame** to:

- **Show now**
- **Take out of rotation**, or put it back
- **Show a still picture instead** or **Run it live**, for generative pieces
- **Fill the screen with this piece** or **Show all of this piece**
- **Edit title, artist and shape**
- **Move earlier** or **Move later**
- **Remove from frame**, tapping twice to confirm

## 7. Make slideshows and adjust the display

### Slideshows

1. Under **Slideshows**, tap **New slideshow** and give it a name.
2. Choose how often it changes under **Change every**. It starts at 5 minutes, and ranges from 10 seconds to 1 day.
3. Tap pieces in the order you want them to play. Numbers show the order. Tick **Shuffle** to mix them up.
4. To build one by type, such as only portrait pieces, use the filter buttons and tap **Add all … shown**.
5. Tap **Save and play**, or **Save** to keep it for later.
6. Use **Add more from my wallet** inside a slideshow to add new pieces straight to it.

**Everything on the frame** is always available too. Tap **Play** beside any slideshow to switch to it.

### Display settings

| Setting | What it does |
| --- | --- |
| Time per piece | How long each piece shows when no slideshow is playing |
| Shuffle | Random order, every piece once before any repeats |
| Size | Show all of each piece, or fill the screen |
| Turn | Rotate the picture for portrait or upside-down hanging |
| Title tag | The title and artist in the bottom right: always, for 12 seconds, or off |
| Color around art | The color shown around pieces that don't fill the screen |
| Video sound | On or off |
| Dark at night | Blank the screen between two times |
| Ask for a code to connect | Require the 6-digit code once per browser (recommended) |

The artist on the title tag comes from the NFT's own details where it has one. Otherwise the collection name is shown, and you can type the artist under **Edit title, artist and shape**.

### Screen resolution

The **Display** section says what size art is drawn at. If the frame's screen offers a sharper setting, a **Try the sharper setting** button appears there. It goes back by itself after 25 seconds unless you confirm that the picture looks right. Not every frame has one.

## 8. Test it, then hang the frame

1. **Test a power cut.** Unplug the frame for 10 seconds, then plug it back in. Within about two minutes, your slideshow should come back on the same piece. "Starting up…" may show briefly.
2. **Test a wireless update while the frame is easy to reach.** See [section 10](#10-updating-art-frame). Reinstalling the same version is allowed, so you can use the same ArtFrame.apk.
3. **Save a backup:** on the frame's page, go to **Backup > Save my setup**.
4. Unplug the frame, unplug the mouse, and tuck the end of the extension cable where you can reach it once the frame is hung.
5. Hang the frame and plug it in.

**About timer switches.** Art Frame starts at power-on and resumes where it left off, so a timer plug works. Cutting power while Android is running carries a small risk to the frame's storage over many years. If your frame has its own power button that stays on, the **Dark at night** setting is the gentler alternative. Either way, keep a recent backup.

## 9. Everyday use

- **From your phone:** open the bookmarked page to change slideshows, add art, or use **Previous**, **Hold** and **Next**.
- **On the frame:** click or tap the screen for the menu: Previous, Hold or Play, Next, switch slideshow, Connect a phone, Copy art from USB, Turn picture, Fill the screen, Android settings, Choose what opens at startup, Close menu.
- **Keyboard shortcuts** on the frame: Left and Right arrows go back and forward, and R turns the picture.

## 10. Updating Art Frame

1. Download the newer **ArtFrame.apk** from the [Releases](../../releases) page.
2. On the frame's page, scroll to **App**. It shows the installed version.
3. Tap **Update the app** and choose the file.
4. **On the frame's screen, click Install.** Android always requires this, and the first time it may also ask you to allow Art Frame to install apps. A tap works on a touchscreen; otherwise plug a mouse into the extension cable.
5. Art Frame restarts by itself. Your art, slideshows and settings stay.

The frame only accepts a newer Art Frame signed with the same key as the one installed. Releases from this project install over each other. An app you build yourself has a different key, so it won't install over a release, or the other way round.

## 11. Troubleshooting

| Problem | Try this |
| --- | --- |
| Can't get out of the TokenFrame app | Use a wired mouse. Try the scroll wheel, a right-click, or dragging from the top or bottom edge. Hold both buttons for 30 seconds, then click them together. Ctrl + Esc on a keyboard. |
| The frame switches itself off at set times | The old app's schedule is still active. During its on-hours, force stop and disable the TokenFrame app. |
| No ArtFrame.apk to click, or "App not installed" | Put the file at the top level of the stick. Try opening it from the Files app. Check the Android version is 5.0 or newer. If an older Art Frame from another source is installed, uninstall it first. |
| The phone can't open the frame's address | Use the same Wi-Fi as the frame, not a guest network. Type the number address exactly, including `:8080`. Click the frame's screen and choose Connect a phone to check the address, since routers sometimes change it. |
| "Open the frame by its number address" | Use the address with numbers, such as `http://192.168.1.20:8080`, not a name. |
| "Alchemy didn't accept the key" | Copy the key again with the Copy button in Alchemy. A brand new key can take a few minutes to work. |
| A network "couldn't be checked" | Turn that network on for your app in Alchemy. |
| A piece "wasn't added" | Its file may be offline or in a format the frame can't show, such as audio or 3D. Try again later, or skip it. |
| Spam pieces show up | They're hidden by default. Untick "Also show … that look like spam". |
| A piece looks soft or blurry | Tap it to see its size. If it's small, that may be the largest version on record. If it was hung with 2.1 or older, leave the frame on for a while so it can look for a better file. |
| A piece has no shape, or the wrong one | Tap it, choose Edit title, artist and shape, and pick one. |
| A live piece runs slowly | Tap it and choose Show a still picture instead. |
| "Ready for art" after a power cut, with art already added | Update to the newest release, which waits for storage at power-on. Then load your backup with Backup > Load a setup. |
| The picture is sideways | Click the screen and choose Turn picture, or use Turn under Display. |
| You lost the 6-digit code | Click the frame's screen and choose Connect a phone. |

## 12. Going back to TokenFrame

1. Click the frame's screen and choose **Android settings**.
2. Go to **Settings > Apps > TokenFrame** and choose **Enable**.
3. Choose **Choose what opens at startup** (or **Default apps > Home app**) and pick TokenFrame.
4. To remove Art Frame, go to **Settings > Apps > Art Frame > Uninstall**. This also deletes its saved art and settings, so save a backup first if you might return.

## 13. Privacy and safety

- **Your wallets are never at risk.** Art Frame reads public addresses only. It never asks for a recovery phrase or private key, never connects to a wallet, and can't sign or move anything.
- **Your Alchemy key stays on the frame.** The frame's page only shows whether a key is saved, and backup files leave it out.
- **The frame's page is only reachable on your home Wi-Fi**, unless your router forwards port 8080 to it, which you shouldn't set up.
- **Leave "Ask for a code to connect" on** unless only people you trust use your Wi-Fi. Without it, anyone on your network could change what the frame shows.
- **What the frame contacts:** Alchemy, to read wallets, and the sites that host the art (such as IPFS gateways and Arweave). Like any browsing, those sites see your home internet address. There are no accounts, ads or tracking.
- **Only hang art you trust.** Live pieces are web pages that run on the frame.
