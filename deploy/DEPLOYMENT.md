# Ücretsiz üretim dağıtımı

Bu dağıtım düzeni Cloudflare Pages üzerinde React/Vite frontend, Fly.io üzerinde Spring Boot backend ve Neon üzerinde PostgreSQL kullanır.

## 1. Neon

1. Neon'da ücretsiz bir proje ve PostgreSQL veritabanı oluştur.
2. JDBC bağlantı stringini kopyala.
3. Fly.io secrets olarak aşağıdaki değerleri ayarla:

```bash
fly secrets set \
  DB_URL='jdbc:postgresql://HOST/DATABASE?sslmode=require' \
  DB_USERNAME='USERNAME' \
  DB_PASSWORD='PASSWORD' \
  APP_ALLOWED_ORIGINS='https://app.example.com' \
  COOKIE_DOMAIN='.example.com'
```

## 2. Fly.io

1. Fly CLI kur ve giriş yap: `brew install flyctl && fly auth login`
2. `fly.toml` içindeki `app` değerini küresel olarak benzersiz bir adla değiştir.
3. `fra` bölgesini kullanımına uygun değiştir.
4. Volume oluştur: `fly volumes create message_data --size 5 --region fra`
5. Uygulamayı dağıt: `fly deploy`

Tek backend instance kullanılır. WebSocket/varlık bildirimi basit broker ve bellekte tutulduğu için ölçeklemeden sonra birden fazla instance çalıştırma.

## 3. Cloudflare Pages

1. GitHub reposunu Cloudflare Pages'e bağla.
2. Build directory: `frontend`
3. Build command: `npm run build`
4. Output directory: `dist`
5. Environment variables:

```text
VITE_API_BASE_URL=https://api.example.com
VITE_WS_URL=wss://api.example.com/ws
```

## 4. Domain ve DNS

- Frontend: `app.example.com`
- Backend: `api.example.com`
- Fly.io backend'e özel domain ekle ve DNS/sertifika kur: `fly certs add api.example.com`
- Cloudflare Pages'te `app.example.com` özel domainini ekle.
- `COOKIE_DOMAIN` iki host için ortak üst alan adı olmalıdır (`example.com`, başında nokta ile).

## 5. Canlı doğrulama

Kayıt/giriş, oturumun yenileme sonrası kalması, CSRF, birebir/grup sohbet, STOMP mesaj teslimi, çevrimiçi durumu, profil ve grup medya yükleme/indirme akışlarını test et.
