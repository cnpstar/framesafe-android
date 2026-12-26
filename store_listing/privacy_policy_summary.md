# FrameSafe — Privacy Policy & Play Console Data Safety Summary

**Package Name:** `com.cnpstar.framesafe`  
**Category:** Tools / Utilities (Video & Photo Helper)  
**Processing Model:** 100% On-Device (Zero Server / Zero Cloud Upload)

---

## English (EN) — Privacy Policy Summary

1. **Zero Media Collection & Zero Upload**
   - All videos and photos you select remain exclusively on your device.
   - FrameSafe does **not** upload, store, or process your media on any external server.
   - FrameSafe does **not** request `READ_MEDIA_IMAGES`, `READ_MEDIA_VIDEO`, or `WRITE_EXTERNAL_STORAGE`. Media selection uses the zero-permission **Android Photo Picker**; saving uses **MediaStore** (`Pictures/FrameSafe` for raster images, `Downloads/FrameSafe` for SVG); sharing uses app-scoped **FileProvider**.
2. **No Accounts & No Personal Profiles**
   - FrameSafe requires no sign-up, login, email address, phone number, contacts, or location permissions.
3. **Advertising & Consent (Google AdMob + Google UMP)**
   - FrameSafe uses only the official **Google Mobile Ads (`play-services-ads`)** and **Google User Messaging Platform (`user-messaging-platform`)** SDKs. No third-party mediation SDKs are included.
   - Ad initialization (`MobileAds.initialize`) and ad loading start only after UMP consent completes and `consentInfo.canRequestAds()` returns `true`.
   - Users in EEA/UK/Switzerland (and other applicable regions) can update or withdraw ad consent at any time via **Settings → Privacy & Ad Preferences** inside the app.
   - Google AdMob may process device identifiers (Advertising ID), IP address / coarse region, and ad interaction diagnostics in accordance with [Google's Privacy Policy](https://policies.google.com/privacy).
4. **Local Preferences**
   - UI toggle states (last free platform, contrast mode, crop guides) are stored locally via Jetpack DataStore on the device and are never transmitted.
5. **Pre-Launch Checklist (Developer Action Required)**
   - Host full Privacy Policy HTML page at your developer domain.
   - Publish verified `app-ads.txt` at your developer website root matching your AdMob publisher ID.
   - Replace official Google test AdMob IDs via `ADMOB_PROD_*` Gradle properties/environment variables before uploading the signed production AAB.
   - Complete Google Play **EU DSA Trader Status** declaration and **Data Safety** form (Device/Other IDs & Diagnostics collected by Google Mobile Ads SDK for Advertising/Analytics; Photos/Videos: **Not collected**).

---

## Türkçe (TR) — Gizlilik Politikası ve Veri Güvenliği Özeti

1. **Sıfır Medya Toplama ve Sıfır Sunucu Yüklemesi**
   - Seçtiğiniz tüm video ve fotoğraflar yalnızca cihazınızda işlenir; hiçbir sunucuya yüklenmez veya saklanmaz.
   - FrameSafe, `READ_MEDIA_IMAGES`, `READ_MEDIA_VIDEO` veya `WRITE_EXTERNAL_STORAGE` izni **istemez**. Medya seçimi izinsiz **Android Photo Picker**, kayıt **MediaStore** (`Pictures/FrameSafe` ve SVG için `Downloads/FrameSafe`), paylaşım **FileProvider** üzerinden yapılır.
2. **Hesap Yok, Kişisel Profil Yok**
   - Uygulama üyelik, giriş, e-posta, telefon numarası, rehber veya konum izni gerektirmez.
3. **Reklam ve Rıza Yönetimi (Google AdMob + Google UMP)**
   - Yalnızca resmi **Google Mobile Ads (`play-services-ads`)** ve **Google User Messaging Platform (`user-messaging-platform`)** SDK’ları kullanılır; üçüncü parti mediation SDK yoktur.
   - Reklam SDK’sı başlatma (`MobileAds.initialize`) ve reklam yükleme, yalnızca UMP rıza akışı tamamlanıp `consentInfo.canRequestAds()` `true` olduğunda başlar.
   - AEA/BK/İsviçre ve ilgili bölgelerdeki kullanıcılar, rıza tercihlerini uygulama içindeki **Ayarlar → Gizlilik ve Reklam Tercihleri** satırından dilediği zaman yeniden açabilir.
4. **Yerel Tercihler**
   - Arayüz anahtar tercihleri (son ücretsiz platform, kontrast modu, kırpma kılavuzları) yalnızca cihaz içinde Jetpack DataStore ile saklanır.
5. **Yayın Öncesi Geliştirici Kontrol Listesi**
   - Tam Gizlilik Politikası metnini geliştirici alan adınızda yayınlayın.
   - Geliştirici web sitenizin kök dizininde AdMob yayıncı kimliğinizi içeren `app-ads.txt` dosyasını doğrulayın.
   - Üretim sürümü imzalamadan önce `ADMOB_PROD_*` değişkenleriyle kendi AdMob kimliklerinizi bağlayın.
   - Play Console üzerinde **AB DSA Trader Status** ve **Veri Güvenliği** formunu (Google Mobile Ads SDK için Cihaz/Diğer Kimlikler ve Tanılama; Fotoğraf/Video: **Toplanmıyor**) tamamlayın.
