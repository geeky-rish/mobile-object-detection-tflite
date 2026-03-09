# 📱 Mobile Object Detection — TFLite on Android

> **Real-time object detection** on Android using **MobileNet v2** and **TensorFlow Lite**, running entirely on-device.

[![Android](https://img.shields.io/badge/Platform-Android-green?logo=android)](https://developer.android.com/)
[![TFLite](https://img.shields.io/badge/TFLite-2.16.1-orange?logo=tensorflow)](https://www.tensorflow.org/lite)
[![Model](https://img.shields.io/badge/Model-MobileNet%20v2-blue)](https://arxiv.org/abs/1801.04381)
[![License](https://img.shields.io/badge/License-MIT-yellow)](LICENSE)

---

## 🎯 Overview

This Android application demonstrates **on-device image classification** by deploying a pretrained **MobileNet v2** model using the **TensorFlow Lite** runtime. The app opens the device camera, captures frames in real-time, and classifies objects from **1,000 ImageNet categories** — all without any network requests.

### Key Features

- 🔥 **Real-time inference** — classifies camera frames every 500ms
- 📷 **Camera2 API** — modern Android camera integration with back-camera auto-focus
- 🏷️ **Top-3 predictions** — displays the three most likely classes with confidence scores
- 🧠 **On-device AI** — no internet required, runs entirely on the phone's CPU
- 📱 **Lightweight** — MobileNet v2 float32 model is only ~14MB

---

## 📸 How It Works

```
┌──────────────┐     ┌──────────────┐     ┌──────────────┐     ┌──────────────┐
│  Camera      │     │  Resize &    │     │  MobileNet   │     │  Top-3       │
│  Frame       │ ──► │  Normalize   │ ──► │  v2 (TFLite) │ ──► │  Predictions │
│  (TextureView)     │  224×224     │     │  Inference   │     │  + Confidence│
└──────────────┘     │  [-1, 1]    │     └──────────────┘     └──────────────┘
                     └──────────────┘
```

1. **Capture** — `TextureView.getBitmap()` grabs a frame from the live camera preview
2. **Preprocess** — Resize to 224×224 pixels, normalize RGB values to [-1, 1]
3. **Inference** — Feed the `ByteBuffer` into the TFLite `Interpreter`
4. **Display** — Show the top-3 predicted classes with confidence percentages

---

## 🏗️ Project Structure

```
Object_detection/
├── app/
│   ├── src/main/
│   │   ├── assets/
│   │   │   ├── model.tflite          # MobileNet v2 float32 (~14MB)
│   │   │   └── labels.txt            # 1001 ImageNet class labels
│   │   ├── java/com/example/object_detection/
│   │   │   ├── MainActivity.java     # Camera2 setup + real-time classification loop
│   │   │   └── Classifier.java       # TFLite model loading, preprocessing, inference
│   │   ├── res/layout/
│   │   │   └── activity_main.xml     # Camera preview + results bar
│   │   └── AndroidManifest.xml       # Camera permission declaration
│   └── build.gradle.kts              # Dependencies (TFLite 2.16.1)
├── build.gradle.kts                  # Top-level Gradle config
├── settings.gradle.kts
└── README.md
```

---

## 🧠 Model Details

| Property | Value |
|---|---|
| **Architecture** | MobileNet v2 (1.0, 224) |
| **Framework** | TensorFlow Lite |
| **Input** | `float32[1, 224, 224, 3]` — RGB image normalized to [-1, 1] |
| **Output** | `float32[1, 1001]` — class probabilities (softmax) |
| **Model Size** | ~14 MB |
| **Classes** | 1,001 (background + 1,000 ImageNet categories) |
| **Source** | [TensorFlow Hosted Models](http://download.tensorflow.org/models/tflite_11_05_08/mobilenet_v2_1.0_224.tgz) |

### What Can It Detect?

The model recognizes **1,000 categories** from ImageNet, including:

| Category | Examples |
|---|---|
| 🧑 People | — (classified by attributes like clothing) |
| 🐕 Animals | dog breeds, cats, birds, fish, insects |
| 🚗 Vehicles | cars, trucks, bicycles, boats, planes |
| 🍎 Food | fruits, vegetables, dishes |
| 🏠 Objects | furniture, electronics, tools, clothing |
| 🌿 Nature | flowers, trees, landscapes |

---

## 🛠️ Tech Stack

| Component | Technology |
|---|---|
| **Language** | Java 17 |
| **Min SDK** | Android 7.0 (API 24) |
| **Target SDK** | Android 16 (API 36) |
| **Camera** | Camera2 API |
| **ML Runtime** | TensorFlow Lite 2.16.1 |
| **Model** | MobileNet v2 (pretrained on ImageNet) |
| **Build System** | Gradle (Kotlin DSL) |

---

## 🚀 Getting Started

### Prerequisites

- **Android Studio** Ladybug or later
- **Android phone** with API 24+ (Android 7.0+)
- **USB cable** for deployment (or wireless debugging)

### Build & Run

```bash
# 1. Clone the repo
git clone https://github.com/geeky-rish/mobile-object-detection-tflite.git

# 2. Open in Android Studio
#    File → Open → select the cloned folder

# 3. Connect your phone with USB debugging enabled

# 4. Click ▶ Run (or Shift + F10)
```

### First Launch

1. The app will request **camera permission** — tap **Allow**
2. The camera preview opens immediately
3. Point your phone at objects → predictions appear at the bottom
4. **Top-3 results** update every 500ms in real-time

---

## 📂 Core Components

### `Classifier.java`

The ML inference engine:

- **`loadModelFile()`** — Memory-maps the `.tflite` model from assets for efficient loading
- **`loadLabels()`** — Reads 1,001 class names from `labels.txt`
- **`classifyImage(Bitmap)`** — Full pipeline: resize → normalize → infer → top-3 results
- Uses `ByteBuffer` for optimal memory performance with TFLite

### `MainActivity.java`

The camera and UI controller:

- **Camera2 API** — Opens back camera, starts preview on `TextureView`
- **Permission handling** — Runtime camera permission request for Android 6.0+
- **Classification loop** — `Handler` + `Runnable` grabs frames every 500ms
- **Lifecycle management** — Camera and threads properly released on pause/destroy

---

## ⚙️ Configuration

You can tweak these constants in the source code:

| Constant | File | Default | Description |
|---|---|---|---|
| `CLASSIFY_INTERVAL_MS` | `MainActivity.java` | `500` | Inference frequency (ms) |
| `INPUT_SIZE` | `Classifier.java` | `224` | Model input resolution |
| `IMAGE_MEAN` | `Classifier.java` | `128.0` | Pixel normalization mean |
| `IMAGE_STD` | `Classifier.java` | `128.0` | Pixel normalization std |

---

## 📄 License

This project is open source and available under the [MIT License](LICENSE).

---

## 👤 Author

**Rishi Kulkarni**
- GitHub: [@geeky-rish](https://github.com/geeky-rish)
- Email: rishipkulkarni@gmail.com

---

## 🙏 Acknowledgments

- [TensorFlow Lite](https://www.tensorflow.org/lite) — On-device ML framework
- [MobileNet v2](https://arxiv.org/abs/1801.04381) — Sandler et al., 2018
- [ImageNet](https://www.image-net.org/) — Large-scale visual recognition dataset
