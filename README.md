# 🎵 Music Controller Widget

A simple, fast, and fully independent floating music controller for Android.

I built this because I didn’t want to rely on third-party apps that are bloated, slow, or intrusive.
This app gives you direct control over your music — lightweight, minimal, and fully under your control.

---

## 🚀 Features

* 🎧 Floating widget (always on top)
* ⏯️ Play / Pause control
* ⏭️ Next / Previous track
* 🖐️ Drag & reposition anywhere on screen
* ❌ Drag to close (clean UX)
* ⚡ Lightweight and fast
* 🔒 No unnecessary tracking or data collection

---

## 🧠 Why I Built This

Most music controller apps:

* Contain ads
* Track user behavior
* Feel bloated and slow

So I decided to build my own:

* Minimal
* Transparent
* Fully controlled by me

---

## 🛠️ Tech Stack

* **Language:** Kotlin
* **Framework:** Android SDK
* **UI:** XML Layouts
* **Core Components:**

  * Foreground Service (for floating widget)
  * WindowManager (overlay UI)
  * MediaSessionManager (music control)
  * Notification Listener (detect active media)

---

## 🔐 Permissions Explained

This app requires some powerful permissions to function properly:

### 1. Draw Over Other Apps (Overlay)

* Used to display the floating widget on top of other apps
* Required for chat-head style UI

---

### 2. Notification Access

* Used to detect currently playing media
* Allows control over music from different apps (Spotify, YouTube, etc.)

---

### 3. Foreground Service

* Keeps the widget running in the background
* Ensures smooth and continuous control

---

## ⚠️ Important Notes

* You must manually enable permissions:

  * Overlay permission
  * Notification access
* Without these, the app will not function

---

## 📦 APK Download

👉 Download from the **Releases** section:

```
https://github.com/shobhit-jajoo/music-controller/releases
```

---

## 📱 How to Use

1. Install APK
2. Open app
3. Grant required permissions
4. Floating widget will appear
5. Drag it anywhere and control your music 🎵

---

## 🧪 Status

* ✅ Core functionality working
* ✅ Stable floating widget
* 🚧 UI improvements coming
* 🚧 More controls planned

---

## 💡 Future Improvements

* Volume control slider
* Custom themes
* Gesture controls
* Better animations

---

## 🤝 Contributing

This is a personal project, but suggestions are welcome.

---

## 📄 License

MIT License

---

## ⭐ Final Note

This project is built with a simple idea:

> If existing tools don’t meet your expectations, build your own.

---

🔥 Built from scratch, for control and simplicity.
