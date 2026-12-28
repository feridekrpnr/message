# Mesajlaşma uygulaması

Spring Boot, PostgreSQL ve React ile hazırlanmış sade birebir ve grup mesajlaşma uygulaması.

## Gereksinimler

- Java 17 veya üzeri
- Maven 3.9+
- Node.js 20+
- PostgreSQL (varsayılan adres `localhost:5432`)

## Yerel kurulum

Gereksinimler: Java 17+, Maven 3.9+, Node.js 20+ ve PostgreSQL 5432 portunda.

1. PostgreSQL kurulu değilse kurun; macOS'ta DBngin'i açıp PostgreSQL motorunu çalıştırın.
2. PostgreSQL'de `message_app` veritabanı ve uygulama kullanıcısını oluşturun. DBngin'in SQL konsolunda (veya `psql` ile) şu SQL'i çalıştırın; parolayı kendinizin ürettiği uzun bir değerle değiştirin:

   ```sql
   CREATE ROLE message_app LOGIN PASSWORD 'BURAYA_GUCLU_BIR_PAROLA';
   CREATE DATABASE message_app OWNER message_app;
   ```

   Sonraki adımda aynı parolayı `.env.local` içine yazın. Bu rol/veritabanı daha önce oluşturulduysa tekrar `CREATE` etmeyin.
3. Ortam dosyasını bir kez oluşturun:

   ```bash
   cp backend/.env.local.example backend/.env.local
   ```

4. `backend/.env.local` içindeki `DB_USERNAME` ve `DB_PASSWORD` değerlerini yerel PostgreSQL bilgilerinizle doldurun. Bu dosya Git'e eklenmez.
5. Proje kökünden uygulamayı başlatın:

   ```bash
   ./scripts/dev.sh
   ```

   Script PostgreSQL'in açık olduğunu kontrol eder (macOS'ta gerekirse DBngin'i açmayı dener), aynı projeden önceki backend/frontend süreçlerini bulup durdurur, ardından uygulamayı tekrar başlatır. Portu başka bir uygulama kullanıyorsa o sürece dokunmaz ve hata verir. Uygulama `http://127.0.0.1:5173` adresindedir. Servisleri durdurmak için terminalde `Ctrl+C` kullanın. Günlükler `.local/logs/` altındadır.

`APP_SEED_DEMO_USERS=true` ile Ayşe Yılmaz, Mehmet Kaya, Zeynep Demir ve Can Arslan demo hesapları (`pass` parolasıyla) oluşturulur. Ayşe ve Mehmet arasında birkaç güne yayılan 300'den fazla örnek mesajın yanı sıra, dört kişinin katıldığı ve Ayşe'nin yöneticisi olduğu "Hafta Sonu Ekibi" grubunda örnek bir sohbet bulunur.

## Production kurulumu

Production için yerel dosyayı kullanmayın. Sunucuda ayrı, Git'e eklenmeyen dosya oluşturun:

```bash
cp backend/.env.production.example backend/.env.production
chmod 600 backend/.env.production
```

`.env.production` içindeki DB adresini ve kullanıcıyı production PostgreSQL'e göre ayarlayın; `DB_PASSWORD` için sunucuda `openssl rand -hex 32` ile güçlü bir değer üretin. Demo kullanıcılarını kapalı tutun (`APP_SEED_DEMO_USERS=false`) ve görsel depolama yolu için kalıcı, yalnızca uygulamanın yazabildiği bir disk kullanın. Kaynak koduna veya paylaşılan ortama gerçek production sırları eklemeyin.

Backend'i production profiliyle paketleyip başlatın:

```bash
cd backend
mvn clean package
set -a
. ./.env.production
set +a
java -jar target/message-backend-0.0.1-SNAPSHOT.jar
```

Production'da frontend `npm run build` ile statik dosyalara çevrilir ve Nginx gibi bir web sunucusuyla yayınlanır. Reverse proxy `/api` ve `/ws` yollarını backend'e aktarmalı; `/ws` için WebSocket yükseltmesini desteklemelidir. HTTPS ve güvenli cookie ayarları da production proxy alan adıyla birlikte yapılandırılmalıdır. Hibernate şema güncellemesi (`ddl-auto=update`) geliştirme içindir; production şema değişiklikleri kontrollü migration ile yapılmalıdır.

## Özellikler

- Kullanıcı adı ve parola ile kayıt/giriş; parolalar BCrypt ile saklanır.
- HttpOnly oturum cookie'si ve CSRF korumalı HTTP istekleri.
- Kullanıcı bulma, birebir sohbet ve PostgreSQL'de saklanan mesaj geçmişi.
- Bir grup adı belirleyip en az iki kişi seçerek grup sohbeti oluşturma.
- Sohbet başlığından kişi/grup bilgilerini görüntüleme; grup yöneticileri üyeleri yönetici yapabilir ve grup fotoğrafını değiştirebilir.
- Yönetici bilgisi olmayan eski gruplarda ilk üye grup bilgi ekranından yönetici yetkisini alabilir.
- Sohbet açıldığında son mesajlar yüklenir; yukarı kaydırdıkça eski mesajlar sayfalar halinde getirilir.
- STOMP/WebSocket üzerinden anlık mesaj iletimi.
- Sohbetler son mesaja göre sıralanır; kalıcı okunmamış mesaj sayısı ve birebir sohbetlerde okundu işareti gösterilir.
- WebSocket oturumlarına göre çevrimiçi/çevrimdışı kullanıcı göstergesi.
- Sohbet katılımcılarına özel JPEG/PNG görsel ve PDF, Office, metin, ses/video dosyası paylaşımı (dosya başına en fazla 10 MB).

Görsel ve dosyalar varsayılan olarak `backend/uploads/` altında saklanır; `MEDIA_STORAGE_DIR` ile değiştirilebilir. Medya herkese açık statik dosya olarak sunulmaz, yalnızca ilgili sohbetteki kullanıcılar oturum açtıktan sonra erişebilir.

## Teknik dokümantasyon

Uygulamanın mimarisi ve teknik kararları `ReadmeFiles/` klasöründe numaralı dokümanlarda açıklanmıştır:

1. [Proje mimarisi ve kullanılan teknolojiler](ReadmeFiles/1_Proje_Mimarisi_ve_Teknolojiler.md)
2. [Veritabanı yapısı ve mesajların Socket akışı](ReadmeFiles/2_Veritabani_ve_Socket_Akisi.md)
3. [Görsel depolama ve S3'e geçiş yaklaşımı](ReadmeFiles/3_Gorsel_Depo_ve_S3.md)

## Demo hesapları

Yerel geliştirme ortamında `backend/.env.local` dosyasındaki `APP_SEED_DEMO_USERS=true` ayarı dört demo hesabı (`pass` parolasıyla), Ayşe-Mehmet arasında 300'den fazla mesajı ve dört kişinin katıldığı örnek grup sohbetini oluşturur. Seeder mevcut kullanıcıları değiştirmez ve production ortamında etkinleştirilmemelidir. `pass` kısa demo parolasıdır; yeni kayıtlar en az 8 karakter parola gerektirir.
