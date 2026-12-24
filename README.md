# TokenFrame Undead

**Art Frame**, a free replacement app for **TokenFrame** NFT displays, whose maker shut down and stopped supporting its software. It should also run on other Android-based art frames and TVs (Android 5.0 and up).

Art Frame shows pictures, GIFs, videos and live generative pieces from your own wallets. It needs no account with any frame company: your art is saved on the frame, and you manage it from a web page the frame serves on your home Wi-Fi.

Made by [@pman555](https://x.com/pman555) on X (AKA perilous). Not affiliated with TokenFrame. MIT License: free to use, change and share.

## What it does

- **Pick NFTs straight from your wallets.** Add wallet addresses or ENS names, browse what you hold, and tap the pieces to hang. Ethereum, Base, Arbitrum, Optimism, Polygon, Zora, Shape, ApeChain and Abstract are supported. It only reads public addresses: you never connect a wallet or sign anything.
- **The sharpest file on record.** The frame looks past reduced and cropped copies for the full-size original, and swaps in better files for pieces already hung.
- **Automatic tags and filters.** Pieces are tagged portrait, landscape or square, and still, animated, video or live. Filter your wallet, the frame, or a slideshow by any mix.
- **Slideshows.** Make named playlists, each with its own order, timing (10 seconds to a day) and shuffle.
- **Title and artist tag** in the bottom right corner, always shown, briefly shown, or off. Editable per piece.
- **Live generative art** (Art Blocks and similar) runs on the frame, with a still image as a fallback.
- **Survives power cuts.** It starts at power-on and resumes the same slideshow and piece, which suits frames on a timer switch.
- **Portrait or landscape**, fit or fill, background color, and an optional dark-at-night schedule.
- **Wireless updates** from the frame's page, plus backup and restore of your whole setup.
- Pictures and videos from a USB stick, links or uploads work too.

## You'll need

- A free **Alchemy** API key, which the frame uses to read wallets. Sign up at [dashboard.alchemy.com](https://dashboard.alchemy.com), create an app, and turn on the networks your NFTs are on. The key stays on the frame.
- A **wired USB mouse** (a keyboard helps) and a **USB stick**, for the one-time install.

## Install on a TokenFrame

**For the full step-by-step guide, with troubleshooting, see [INSTALL.md](INSTALL.md).** The short version:

1. Download `ArtFrame.apk` from the [Releases](../../releases) page and copy it to a USB stick.
2. Unplug the frame before taking it off the wall. Plug a wired mouse (and keyboard) into its USB port.
3. Power it on and wait about a minute for the old TokenFrame app.
4. Get to Android's Settings: press **Ctrl + Esc** on a keyboard, or with a mouse try the scroll wheel, a right-click (back), or dragging from the top or bottom edge.
5. Go to **Settings > Apps > TokenFrame** and choose **Force stop**, then **Disable** if offered. Check Wi-Fi is connected.
6. Plug in the USB stick, open **Settings > Storage > USB** (or the Files app), click `ArtFrame.apk`, allow installs from this source if asked, then **Install** and **Open**.
7. On the **Ready for art** screen, use **Turn the screen** if the picture is sideways. Then choose **More options > Choose what opens at startup > Art Frame > Always**.
8. Remove the USB stick, hang the frame, and plug it back in.

Tip: leave a USB extension cable plugged in and tucked behind the frame. Updates need one click on the frame's screen.

## Use it

Details for each step are in [INSTALL.md](INSTALL.md).

1. On a phone or computer on the same Wi-Fi, scan the QR code on the frame or type its address, such as `http://192.168.1.20:8080`. Use the number address, and bookmark it.
2. Tap **Choose from my wallet**, paste your Alchemy key, and add your wallets.
3. Pick pieces and tap **Hang on the frame**. The frame downloads them by itself.
4. Make a slideshow under **Slideshows**, and adjust **Display** settings.
5. Use **Backup > Save my setup** now and then.

**Security:** a new install asks for the 6-digit code on its screen once per browser. You can switch that off under **Display > Ask for a code to connect** if only trusted people use your Wi-Fi.

**Updating:** download the newer `ArtFrame.apk`, open the frame's page, go to **App > Update the app**, choose the file, then click **Install** on the frame. Your art and settings stay. Updates must be signed with the same key as the installed app, so updates published here install over the releases published here.

## Try it first

`preview/Art Frame with my wallet.html` is a stand-alone version of the frame's page that reads your real wallets in your browser. Download it and open it in Chrome, Edge or Safari. It can save a setup file that the frame can load.

## Troubleshooting

- **Can't leave the TokenFrame app:** hold both mouse buttons for 30 seconds, then click them together.
- **The frame keeps switching itself off:** the old TokenFrame schedule may still be active. Force stop that app during its on-hours.
- **The phone can't open the frame's address:** check both are on the same Wi-Fi, not a guest network.

## Build it yourself

On Ubuntu or Debian:

```
sudo apt install aapt dalvik-exchange apksigner zipalign default-jdk-headless android-sdk-platform-23
./build.sh
```

This makes `ArtFrame.apk`, signed with your own new key. An app you build won't install over a release from here, or the other way round, because the keys differ.

The `test/` folder runs the frame's web server and library on a computer: `test/Dev.java` with the scripts beside it (Python with Playwright).

## Credits

- Made by [@pman555](https://x.com/pman555) on X (AKA perilous).

- QR code generator by [Project Nayuki](https://www.nayuki.io/page/qr-code-generator-library), MIT License (in `src/io/nayuki/qrcodegen`).
- Wallet data from [Alchemy](https://www.alchemy.com)'s NFT API, using your own key.
- Thanks to the TokenFrame owners who first documented how to get past the dead app.
