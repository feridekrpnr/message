# 3. Görsel deposu ve S3'e geçiş

## 3.1 Mevcut uygulama

Şu an görsel ve dosya ekleri S3'te değil, backend'in yerel dosya sisteminde tutulur. Varsayılan dizin `backend/uploads/` göreli yoludur; `MEDIA_STORAGE_DIR` ile kalıcı bir dizine yönlendirilebilir. Dosyalar UUID tabanlı ad alır. Veritabanında dosyanın ikili içeriği değil, saklama adı, içerik türü ve kullanıcıya gösterilecek orijinal dosya adı saklanır.

Sohbette dosya eki:

- PDF, Word/Excel/PowerPoint, TXT/CSV/RTF, MP3/WAV/OGG/M4A ve MP4/WebM/MOV uzantıları desteklenir. Sohbet eki en fazla 10 MB olabilir; desteklenmeyen uzantılar reddedilir.
- JPEG/PNG görselleri formatı içerikten doğrulanarak gösterilir; diğer ekler indirme olarak sunulur ve `nosniff` başlığı kullanılır. Görsel eki de 10 MB'a kadar olabilir; profil ve grup avatarlarının kendi yükleme sınırı 5 MB'dir.
- Dosyanın kendisi public statik dizin altında sunulmaz. Backend önce oturumu ve kullanıcının sohbet katılımcısı olduğunu doğrular, sonra dosyayı inline gösterir veya indirme olarak döndürür.
- Mesaj eki için `chat_messages` satırında saklama adı, içerik türü ve orijinal dosya adı; profil fotoğrafı için `app_users` satırında avatar dosya metaverisi; grup fotoğrafı için `chats` satırında avatar dosya metaverisi tutulur.
- İlgili dosya uçları `MediaController` ve sohbet/kullanıcı controller'ları üzerinden korunur.

Üretimde yerel disk kullanılacaksa kalıcı volume bağlanmalı, uygulama kullanıcısına sadece gerekli okuma/yazma izinleri verilmeli ve yedekleme planına dahil edilmelidir. Geçici container dosya sistemi görselleri deployment sonrası kaybedebilir.

## 3.2 S3 uyumlu obje deposu neden düşünülebilir?

AWS S3 veya S3 uyumlu bir obje deposu, görsel dosyalarını backend sunucusunun diskinden ayırır. Birden fazla backend instance'ının aynı dosyalara erişmesini ve medya kapasitesini backend diskinden bağımsız ölçeklemeyi kolaylaştırır. Bu mimari şu anda uygulanmış değildir; README'de gelecekteki seçenek olarak belgelenmektedir.

## 3.3 Önerilen S3 tasarımı

1. **Bir storage arayüzü tanımla:** `store`, `open/read`, `delete` gibi küçük işlemleri temsil et. Mevcut filesystem servisi bu arayüzün bir uygulaması olur.
2. **S3 uygulamasını ekle:** AWS SDK for Java v2 ile bucket, region ve endpoint ayarlarını environment variable/secret store üzerinden al. LocalStack veya benzeri bir S3 uyumlu servis entegrasyon testlerinde kullanılabilir.
3. **Metadata'yı PostgreSQL'de bırak:** veritabanında provider dosya anahtarı (object key), content type ve gerekliyse boyutu tut. Public URL veya erişim anahtarı saklama.
4. **Güvenli okuma modelini koru:** mevcut HTTP endpoint'i oturum ve sohbet üyeliğini doğruladıktan sonra görseli backend üzerinden stream edebilir. Alternatif olarak doğrulama sonrasında kısa ömürlü pre-signed URL üretilebilir; bu durumda URL'nin süre sınırı ve log/referrer sızıntısı dikkatle ele alınmalıdır.
5. **Yükleme doğrulamasını koru:** yalnızca uzantıya güvenme; gerçek format, maksimum byte boyutu ve piksel sınırını doğrula. Bucket'ı public yapma.
6. **Tutarlılık ve silme akışını ekle:** dosya yüklemesi başarılı olup DB transaction'ı başarısız olursa sahipsiz obje kalabilir. Temizleme/tekrar deneme yaklaşımı belirle; DB kaydı silinince objeyi de güvenli şekilde sil.
7. **Taşıma ve yedekleme planla:** mevcut `uploads/` dosyalarını key'lere kopyala, kayıtları kontrollü güncelle, checksum/erişim testleri yap ve geri dönüş süreci belirle.

## 3.4 Yapılandırma ve sırlar

Bucket adı, region, endpoint, access key veya secret key kaynak koda yazılmamalıdır. Production'da IAM role/workload identity tercih edilmeli; statik anahtar gerekiyorsa secret manager veya platformun korunan secret yapılandırması kullanılmalıdır. S3 endpoint'i public olsa bile objeler private kalmalı ve erişim backend yetkilendirmesinden geçmelidir.

S3'e geçiş öncesinde depolama maliyeti, lifecycle/retention, veri bölgesi, yedekleme, şifreleme ve kullanıcı görsellerinin silinme gereksinimleri belirlenmelidir.

## 3.5 Gelecekte değerlendirilebilecek geliştirmeler

- Avatar/görsel thumbnail üretimi ve istemciye uygun boyutlarda sunum.
- Zararlı içerik taraması ve rate limit'i.
- Geçici upload URL'leriyle backend üzerinden dosya aktarımını azaltma.
- Obje yaşam döngüsü, kota ve kullanıcı isteğiyle silme politikası.
- Dosya deposu hatalarında retry ve orphan object temizliği.
