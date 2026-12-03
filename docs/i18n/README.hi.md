# FretPulse (फ़्रेटपल्स)

**बिना विज्ञापन, बिना ट्रैकिंग और ओपन सोर्स: ऑफ़लाइन म्यूज़िक स्लो-डाउनर, A-B अभ्यास लूपर, सब-सेंट YIN/MPM क्रोमैटिक स्ट्रोब ट्यूनर, हैप्टिक टैप-टेम्पो मेट्रोनोम और ऑन-डिवाइस कॉर्ड व स्टेम फ़ोकस लैब।**

> **भाषाएँ:** [English](../../README.md) | [Español](README.es.md) | [Português (Brasil)](README.pt-BR.md) | [Français](README.fr.md) | [Deutsch](README.de.md) | [Italiano](README.it.md) | [日本語](README.ja.md) | [한국어](README.ko.md) | [简体中文](README.zh-CN.md) | **हिन्दी** | [Bahasa Indonesia](README.id.md) | [Türkçe](README.tr.md) | [العربية](README.ar.md)

[![Google Play](https://img.shields.io/badge/Google%20Play-FretPulse-047857?logo=googleplay&logoColor=white)](https://play.google.com/store/apps/details?id=io.appfactory.fretpulse)
[![F-Droid](https://img.shields.io/badge/F--Droid-FOSS%20Build-1976D2?logo=fdroid&logoColor=white)](https://f-droid.org/packages/io.appfactory.fretpulse/)
[![IzzyOnDroid](https://img.shields.io/badge/IzzyOnDroid-FOSS%20APK-B45309?logo=android&logoColor=white)](https://apt.izzysoft.de/fdroid/index/apk/io.appfactory.fretpulse)
[![GitHub Releases](https://img.shields.io/badge/GitHub%20Releases-Signed%20FOSS%20APK-181715?logo=github&logoColor=white)](../../../../releases)
[![License](https://img.shields.io/badge/License-Apache%202.0-D97706.svg)](../../LICENSE)

पैकेज आईडी: `io.appfactory.fretpulse` · संस्करण: `1.0.0` (`10000`) · न्यूनतम SDK: `26` (Android 8.0) · लक्ष्य SDK: `35` (Android 15) · स्टैक: Kotlin, Jetpack Compose, Material 3, Room, DataStore, Glance, MediaSession, ऑन-डिवाइस DSP

---

## लूथियर बेंच डिज़ाइन और नेटिव Android सुविधाएँ

FretPulse को एक **स्पर्शनीय वाद्य यंत्र** (*Luthier Bench*) के रूप में बनाया गया है—म्यूज़िक स्टैंड और पेडलबोर्ड के लिए उच्च-कंट्रास्ट ध्वनिक टेलीमेट्री, बिना किसी लॉगिन दीवार के।

| आयाम | FretPulse कार्यान्वयन |
| :--- | :--- |
| **पेपर आइवरी लाइट** | गर्म आइवरी कैनवास (`#F7F4EC`), चारकोल स्याही (`#181715`), एम्बर (`#B45309`) और सुर मिलने पर एमराल्ड लॉक (`#047857`) |
| **मैट बेकेलाइट डार्क** | मैट बेकेलाइट कैनवास (`#131417`), गर्म आइवरी पाठ (`#F2EFE7`), चमकदार एम्बर सुई (`#F59E0B`) और एमराल्ड (`#34D399`) |
| **डायनामिक रंग** | मुख्य पैलेट सुरक्षित रखने हेतु Material You डिफ़ॉल्ट रूप से बंद (`dynamicColor = false`), सेटिंग्स में वैकल्पिक |
| **ऑसिलोस्कोप व हैप्टिक** | `TunerOscilloscopeCanvas` `\|cents\| <= 3.0` पर एमराल्ड में लॉक होता है; `WaveformLooperCanvas` A-B मार्करों पर स्पर्श प्रतिक्रिया देता है |
| **MediaSession नियंत्रण** | `PracticePlaybackService` लॉक-स्क्रीन और सूचना में **A पर जाएँ**, **चलाएँ/रोकें** और **-5% गति** नियंत्रण देता है |
| **ऑडियो शेयर टारगेट** | `audio/*` के लिए `ACTION_SEND` और `ACTION_VIEW` ट्रैक को सीधे A-B लूपर में खोलते हैं |
| **Glance विजेट** | `FretPulseWidget` अभ्यास स्ट्रीक, कुल मिनट, अंतिम स्वर और ट्यूनर/लूपर शॉर्टकट दिखाता है |
| **ऐप शॉर्टकट** | `shortcuts.xml` द्वारा **क्रोमैटिक ट्यूनर**, **टैप मेट्रोनोम** और **A-B लूपर** तक सीधी पहुँच |

---

## निःशुल्क बनाम Pro स्तर (100% ऑन-डिवाइस DSP)

| क्षमता | निःशुल्क स्तर | Pro स्तर (ऑन-डिवाइस DSP) |
| :--- | :---: | :---: |
| सब-सेंट YIN/MPM क्रोमैटिक व स्ट्रोब ट्यूनर (गिटार, बास, युकुलेले, वायलिन + Drop-D, DADGAD, Open-G व कस्टम) | हाँ | हाँ |
| ज़ीरो-ड्रिफ़्ट हैप्टिक टैप-टेम्पो मेट्रोनोम (`2/4`–`12/8`, विषम ताल `5/4`, `7/8`, उपविभाजन, म्यूट करने योग्य बीट बार) | हाँ | हाँ |
| असीमित ऑफ़लाइन A-B लूपर और WSOLA टाइम-स्ट्रेचर (`0.35x`–`1.5x`, `+/-12` सेमीटोन ट्रांसपोज़) | हाँ | हाँ |
| स्पर्शनीय A-B मार्करों वाला इंटरैक्टिव वेवफ़ॉर्म और Room गीत प्रीसेट | हाँ | हाँ |
| ऑन-डिवाइस FFT क्रोमाग्राम / विटर्बी कॉर्ड, की और BPM एक्सट्रैक्टर + गिटार/युकुलेले/पियानो वॉइसिंग व कैपो सुझाव | — | हाँ |
| ऑन-डिवाइस हार्मोनिक/परकशन (HPSS) और Mid-Side/बैंडपास फ़ोकस आइसोलेटर (वोकल / लीड / बास) | — | हाँ |
| प्रगतिशील स्पीड-रैम्प ट्रेनर (हर N लूप पर `65% -> 100%` तक `+5%` स्वतः वृद्धि) | — | हाँ |
| ऑफ़लाइन निर्यात: ChordPro (`.cho`), प्रिंट करने योग्य A4 PDF अभ्यास शीट व धीमा/ट्रांसपोज़ किया गया A-B WAV क्लिप | — | हाँ |

---

## गोपनीयता और दोहरी फ़्लेवर संरचना (`foss` बनाम `play`)

| गारंटी | `foss` फ़्लेवर (`app/src/foss/`) | `play` फ़्लेवर (`app/src/play/`) |
| :--- | :--- | :--- |
| **नेटवर्क अनुमति** | **शून्य `INTERNET` अनुमति** — पूर्णतः ऑफ़लाइन | `INTERNET` और `ACCESS_NETWORK_STATE` केवल वैकल्पिक साइन-इन और बैकअप के लिए |
| **DSP और संग्रहण** | **100% ऑफ़लाइन** (Room, DataStore, AudioRecord/AudioTrack, MediaCodec) | **100% ऑफ़लाइन** (समान DSP इंजन और स्थानीय संग्रहण) |
| **SDK और विज्ञापन** | **शून्य GMS, शून्य Firebase, शून्य विज्ञापन, शून्य ट्रैकर** | **शून्य विज्ञापन**; Google OAuth + Firebase Auth/Firestore `app/src/play/` में पृथक |

---

## स्रोत से बिल्ड करें और लाइसेंस

**JDK 17** और **Android SDK 35** आवश्यक हैं। **Apache License 2.0** ([`LICENSE`](../../LICENSE)) के अंतर्गत लाइसेंस प्राप्त; बंडल फ़ॉन्ट (`Space Grotesk`, `Atkinson Hyperlegible`, `JetBrains Mono`) **SIL OFL 1.1** के अंतर्गत हैं।

```bash
./gradlew assembleFossDebug
./gradlew testFossDebugUnitTest
./gradlew assembleFossRelease
```
