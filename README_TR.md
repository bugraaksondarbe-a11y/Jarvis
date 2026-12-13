# JARVIS – Android uygulama başlangıç projesi

Bu proje, Android'e APK olarak kurulabilen bir JARVIS arayüzü ve OpenAI API kullanan ayrı bir Python sunucusu içerir.

## Önemli mimari
- Android uygulaması: sohbet ekranı, görsel üretme ekranı, ayarlar.
- Backend sunucusu: OpenAI API anahtarını güvenli tutar ve API çağrılarını yapar.
- Kullanıcı kuralları: uygulama içindeki Ayarlar ekranında düzenlenir; telefonda saklanır ve her istekte sunucuya gönderilir.
- API anahtarını APK içine veya Android uygulamasına KOYMAYIN.

## Ön koşullar
1. OpenAI Platform'dan yeni bir API anahtarı oluşturun. Daha önce sohbette paylaşılan anahtarı iptal edin.
2. Backend'i HTTPS destekleyen bir sunucuya (ör. kendi VPS'iniz veya güvenilir bir bulut uygulama platformu) dağıtın.
3. Android uygulamasındaki Ayarlar > Sunucu adresi bölümüne backend HTTPS adresinizi yazın.
4. APK'yı GitHub Actions ile oluşturabilirsiniz (aşağıda).

## Backend'i yerelde çalıştırma (bilgisayar önerilir)
```bash
cd backend
python -m venv .venv
source .venv/bin/activate
pip install -r requirements.txt
cp .env.example .env
# .env dosyasına OPENAI_API_KEY değerini girin
uvicorn app:app --host 0.0.0.0 --port 8000
```
Windows PowerShell'de etkinleştirme:
`.venv\\Scripts\\Activate.ps1`

`OPENAI_MODEL=gpt-6.2-sol` ve `OPENAI_IMAGE_MODEL=gpt-image-2.5-flare` örnek varsayılanlardır; API hesabınızda erişilebilir olduklarını kontrol edin. Model adları `.env` içinden değiştirilebilir. Model erişimi ve fiyatlandırma hesabınıza bağlıdır.

## APK oluşturma
1. Kaynakları GitHub deposuna yükleyin.
2. GitHub Actions sekmesinde `Build Android APK` iş akışını çalıştırın.
3. İşlem tamamlanınca `jarvis-debug-apk` artifact'ini indirin.
4. APK'yı Android telefonunuza aktarın ve kurun.

## Güvenlik notları
- Backend'i internete açıyorsanız HTTPS kullanın.
- Üretim ortamında ayrıca kullanıcı kimlik doğrulaması, istek limiti ve harcama limiti ekleyin.
- Bu örnekte temel bir `X-Jarvis-Client-Token` koruması bulunur. Bu tek başına güçlü kimlik doğrulaması değildir; gerçek kullanıcı girişi ve oran sınırlamasıyla güçlendirilmelidir.
- API anahtarınızı sohbetlere, GitHub'a veya APK'ya koymayın.
- Görsel üretimi ve model kullanımı API ücretine tabidir.
