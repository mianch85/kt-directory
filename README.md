# Astra Wake

An Android companion app that listens locally for a custom wake phrase with
[Picovoice Porcupine](https://picovoice.ai/platform/porcupine/) and hands a
detection off to the user's current Android assistant.

## What V1 does

- Imports a platform-specific Porcupine `.ppn` wake-word model.
- Runs detection on-device in a user-started microphone foreground service.
- Shows a persistent notification for as long as listening is enabled.
- Provides a ten-attempt calibration view with hit/miss tracking and adjustable
  sensitivity.
- Opens the current default Android assistant after a detection.

The app does **not** request the Android assistant role. This lets ChatGPT (or
another assistant) remain the selected assistant while Astra acts only as the
wake-word companion.

## Setup

1. Create an Android wake-word model in the Picovoice Console and download its
   `.ppn` file.
2. Obtain a Picovoice AccessKey.
3. Build and install the app, enter the key, and import the model on the **Wake
   phrase** screen.
4. Use **Sensitivity / test** to calibrate, then enable **Listening**.

```bash
./gradlew test
./gradlew assembleDebug
```

The first start must come from the visible app so Android can grant microphone
access and start the microphone foreground service. The service does not try to
silently restart after a reboot or after the OS/user stops it.
