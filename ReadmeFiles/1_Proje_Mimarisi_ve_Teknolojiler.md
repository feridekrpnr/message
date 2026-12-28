# 1. Proje mimarisi ve kullanılan teknolojiler

Bu doküman, mesajlaşma uygulamasının ana parçalarını ve bunların nasıl birlikte çalıştığını açıklar. README'de belirtilen yerel kurulum adımları geçerlidir; bu doküman mimariyi anlamak ve geliştirme yapmak içindir.

## 1.1 Genel mimari

Uygulama tarayıcıda çalışan React istemcisi, REST ve WebSocket uçları sunan Spring Boot backend'i ve PostgreSQL veritabanından oluşur.

```text
Tarayıcı
  React 19 + Vite
       │ HTTP/JSON, multipart       │ WebSocket/STOMP
       └──────────────┬─────────────┘
                      ▼
             Spring Boot 3.5
          Spring MVC / Security
       Spring Data JPA / WebSocket
                │          │
        PostgreSQL     Görsel dosyaları
```

Geliştirme sırasında Vite, `/api` isteklerini `localhost:8080` adresindeki backend'e; `/ws` bağlantısını da aynı backend'in WebSocket ucuna yönlendirir. Üretimde frontend statik dosyalar olarak yayınlanır. Reverse proxy `/api` ve `/ws` isteklerini backend'e aktarmalıdır.

## 1.2 Teknoloji yığını

| Alan | Teknoloji | Uygulamadaki rolü |
|---|---|---|
| Backend dili | Java 17 | Uygulama ve iş kuralları |
| Backend çatısı | Spring Boot 3.5 | HTTP servisinin yapılandırılması ve çalıştırılması |
| HTTP API | Spring Web MVC | Giriş, profil, sohbet, geçmiş ve medya uçları |
| Kimlik doğrulama | Spring Security | Oturum, yetkilendirme, BCrypt parola özeti ve CSRF koruması |
| Veri erişimi | Spring Data JPA / Hibernate | Java entity'lerini ilişkisel tablolara eşleme |
| Veritabanı | PostgreSQL | Kullanıcılar, sohbetler, katılımcılar ve mesaj metaverisi |
| Gerçek zamanlı iletişim | Spring WebSocket + STOMP | Anlık mesaj, çevrimiçi durumu ve grup profil güncellemeleri |
| Frontend | React 19 | Mesajlaşma arayüzü ve istemci durumu |
| Frontend geliştirme/build | Vite 6 | Yerel geliştirme sunucusu, proxy ve production build |
| Frontend Socket istemcisi | `@stomp/stompjs` | STOMP bağlantısı, topic ve kullanıcı kuyruklarına abonelik |
| Görsel doğrulama | Java ImageIO | Dosya türü ve görsel boyutlarının denetlenmesi |

## 1.3 Kaynak kodu haritası

- `backend/src/main/java/dev/message/auth/`: kayıt, giriş, çıkış ve oturum uçları.
- `backend/src/main/java/dev/message/chat/`: sohbet/mesaj modeli, REST uçları, iş kuralları ve STOMP mesaj alıcısı.
- `backend/src/main/java/dev/message/config/`: Spring Security ve WebSocket/STOMP yapılandırması.
- `backend/src/main/java/dev/message/media/`: görsellerin dosya sistemine kaydedilmesi.
- `backend/src/main/java/dev/message/presence/`: WebSocket oturumlarından çevrimiçi kullanıcı durumunun hesaplanması.
- `backend/src/main/java/dev/message/user/`: kullanıcı modeli, profil ve demo verileri.
- `frontend/src/App.jsx`: ana arayüz ve ekran akışları.
- `frontend/src/api.js`: HTTP istekleri, oturum cookie'si ve CSRF token yönetimi.
- `frontend/src/style.css`: arayüz stilleri.
- `frontend/src/main.jsx`: React uygulamasının giriş noktası.

## 1.4 Sorumlulukların ayrımı

1. React arayüzü kullanıcı etkileşimlerini yönetir ve HTTP ya da STOMP üzerinden backend'e istek gönderir.
2. Controller'lar istekleri alır, kimliği doğrulanmış kullanıcıyı Spring Security `Principal` bilgisinden belirler ve servis katmanına aktarır.
3. Servis katmanı yetki ve iş kurallarını uygular. Örneğin, bir kullanıcı yalnızca katılımcısı olduğu sohbetin geçmişini okuyabilir.
4. Repository/JPA katmanı veritabanı sorgularını yürütür.
5. Mesaj metni ve dosya metaverisi PostgreSQL'de tutulur; görselin ikili içeriği yapılandırılmış dosya deposunda tutulur.

Bu ayrım, istemci görünümünü veritabanı sorgularından ve yetki kurallarını UI davranışından bağımsız tutar. Güvenlik kontrolleri backend'de uygulanır; istemcide bir düğmeyi gizlemek yetki kontrolü yerine geçmez.

## 1.5 Oturum ve istek güvenliği

- Kullanıcı adı/parola girişi Spring Security oturumu oluşturur; tarayıcı oturum cookie'sini isteklerde otomatik gönderir.
- Oturum cookie'si `HttpOnly` ve `SameSite=Lax` olarak ayarlanmıştır.
- Parolalar BCrypt ile hash'lenir; açık metin parola olarak saklanmaz.
- Durum değiştiren HTTP istekleri CSRF token'ı ile gönderilir. Frontend token'ı `/api/auth/csrf` üzerinden alıp `X-XSRF-TOKEN` başlığına koyar.
- WebSocket bağlantısı oturumdaki kullanıcı kimliğiyle ilişkilendirilir. Kimliği doğrulanmamış STOMP `CONNECT` reddedilir.
- Mesaj geçmişi ve görseller, sohbet katılımcılığı backend'de doğrulandıktan sonra verilir.

## 1.6 Şema yönetimi notu

Hibernate `ddl-auto=update` geliştirme kolaylığı için açıktır; mevcut Java entity değişikliklerine göre şemayı güncelleyebilir. Üretimde bu otomatik şema güncellemesi yerine sürümlü ve gözden geçirilen migration'lar kullanılmalıdır. Mevcut `ChatSchemaMigration`, doğrudan sohbet çifti için benzersiz kısmi indeksi PostgreSQL'de oluşturur.
