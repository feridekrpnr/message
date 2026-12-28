# 2. Veritabanı yapısı ve Socket akışı

## 2.1 Temel tablolar

Uygulamanın ana verileri PostgreSQL'de tutulur. Şema JPA entity'leri ve Hibernate tarafından oluşturulup geliştirme ortamında güncellenir.

| Tablo | İçerik |
|---|---|
| `app_users` | Kullanıcı adı, BCrypt parola hash'i, görünen ad ve profil görseli metaverisi |
| `chats` | Birebir/grup sohbeti türü ve grup bilgileri; iki kullanıcı referansı birebir sohbetlerde çifti, grup sohbetlerinde ilk iki katılımcıyı temsil eder |
| `chat_participants` | Grup sohbetlerinin üye ilişkisi |
| `chat_admins` | Grup yöneticisi üyelikleri |
| `chat_messages` | Mesaj metni, gönderen, sohbet, zaman ve varsa medya dosya adı/türü/orijinal adı |
| `chat_read_states` | Her kullanıcı/sohbet çifti için okunan son mesaj ID'si; okunmamış sayısı buradan hesaplanır |

İlişki özeti:

```text
app_users ──< chat_messages >── chats
    │                              │
    ├──< chat_participants >───────┤
    └──< chat_admins >─────────────┘
```

- Her mesaj bir sohbeti ve gönderen kullanıcıyı referans alır. Mesaj metni en fazla 2.000 karakterdir.
- Dosya eki varsa `media_filename` rastgele üretilen depolama adını, `media_content_type` sunulan MIME türünü, `media_original_filename` ise kullanıcıya gösterilen temizlenmiş dosya adını tutar. Dosyanın kendisi veritabanına yazılmaz.
- Birebir sohbetlerde kullanıcı çifti ID sırasına göre saklanır ve PostgreSQL kısmi benzersiz indeksi aynı çift için ikinci birebir sohbetin açılmasını engeller.
- Grup katılımcıları `chat_participants` ilişkisindedir. Grubu oluşturan kullanıcı `created_by_id` ile kaydedilir ve başlangıçta yönetici olur.
- `chat_read_states` içindeki `(chat_id, user_id)` benzersiz çifti son okunan mesaj cursor'ını saklar. Okunmamış sayı, cursor'dan yeni ve başka bir kullanıcı tarafından yazılmış mesajların sayısıdır. İlk kurulumda eski mesajlar mevcut katılımcılar için okundu kabul edilir; böylece migration öncesi tüm geçmiş yeni okunmamış olarak görünmez.
- Grup mesajları için `chat_messages.chat_id` yeterlidir; gönderici bilgisi `sender_id` ile ilişkilidir.
- Mesaj geçmişi en yeni 30 kaydı döndürür. Daha eski sayfalar `beforeId` cursor'ı ile istenir; offset kullanılmaz.

Entity karşılıkları:

- `AppUser` → `app_users`
- `Chat` → `chats`
- `ChatMessage` → `chat_messages`

## 2.2 Anlık mesajın gönderilmesi

Mesaj metni STOMP üzerinden gönderilir:

1. Frontend, authenticated HTTP session cookie'siyle `/ws` WebSocket bağlantısını açar ve STOMP `CONNECT` yapar.
2. Spring Security bu bağlantıyı mevcut HTTP oturumundaki kullanıcıya bağlar. Kimliği olmayan `CONNECT` `WebSocketConfig` inbound interceptor'ında reddedilir.
3. İstemci mesajı `/app/messages` destination'ına `{ chatId, content }` biçiminde gönderir.
4. `/app` prefix'i `MessageWebSocketController.send` metoduna yönlendirir. Kullanıcı adı payload'dan değil, doğrulanmış `Principal`'dan alınır.
5. `ChatService.send` mesajı doğrular, kullanıcının sohbet katılımcısı olduğunu kontrol eder ve mesajı PostgreSQL'e kaydeder.
6. Backend mesajı sohbet katılımcılarının her birine kullanıcı kuyruğu üzerinden iletir: `/user/queue/messages`.
7. Katılımcı frontend'leri bu kuyruğa abone oldukları için yeni mesajı sayfayı yenilemeden görür.
8. Sohbet açık ve tarayıcı görünür durumdayken istemci `/api/chats/{chatId}/read` çağrısıyla son mesajı okundu olarak işaretler. Backend cursor'ı kalıcılaştırır ve okuma makbuzunu yalnızca sohbet katılımcılarının `/user/queue/chat-read` kuyruğuna yayınlar.

```text
React ── STOMP SEND /app/messages ──> MessageWebSocketController
                                            │
                                            ▼
                                ChatService: validate + save
                                            │
                   PostgreSQL <─────────────┘
                                            │
             /user/{username}/queue/messages
                         ┌──────────────────┴─────────────────┐
                      Gönderen                            Alıcılar
```

Sohbet geçmişi REST API üzerinden alınır; WebSocket geçmiş deposu değildir. Böylece bağlantı koptuğunda kalıcı mesajlar veritabanından tekrar yüklenebilir.

## 2.3 STOMP destination'ları

| Destination | Yön | Kullanım |
|---|---|---|
| `/ws` | Bağlantı | WebSocket/STOMP el sıkışma noktası |
| `/app/messages` | İstemci → backend | Yeni metin mesajı |
| `/user/queue/messages` | Backend → tek kullanıcı | Katılımcıya özel yeni mesaj teslimi |
| `/user/queue/chat-read` | Backend → sohbet katılımcıları | Okunan son mesaj cursor'ı; birebir sohbette gönderenin okundu işareti ve sohbet listesindeki sayacın yenilenmesi |
| `/topic/presence` | Backend → aboneler | Çevrimiçi/çevrimdışı kullanıcı güncellemeleri |
| `/topic/chat-profiles` | Backend → aboneler | Grup profil/fotoğrafı güncellemesi |

`/app` uygulama hedeflerinin prefix'idir; `/topic` ve `/queue` ise backend'in basit mesaj broker'ında işlenen hedeflerdir. Presence ve grup profil güncellemeleri istemcide ilgili sohbet/kullanıcı verisiyle eşleştirilir.

## 2.4 Çevrimiçi durumu

`PresenceService`, STOMP bağlantı ve kopma olaylarını dinleyerek bellekte kullanıcı başına aktif oturumları sayar. Bir kullanıcının ilk WebSocket oturumu açıldığında çevrimiçi, son oturumu kapandığında çevrimdışı güncellemesi yayınlanır. Birden fazla sekme/cihaz açıkken bir sekmenin kapanması kullanıcıyı yanlışlıkla çevrimdışı yapmaz.

Şu anki presence kayıtları ve Spring simple broker tek backend sürecinin belleğindedir. Birden fazla backend instance'ına geçişte ortak presence deposu ve harici mesaj broker'ı kullanılması gerekir; yalnızca PostgreSQL'i paylaşmak bu bellekteki durumu ortak hale getirmez.

## 2.5 Basit broker ve ölçekleme

Spring `enableSimpleBroker("/queue", "/topic")` kullanımı geliştirme ve tek backend instance'ı için basit bir başlangıç sağlar. Bu broker mesajları kalıcı saklamaz ve birden fazla backend sürecine dağıtmaz; mesajların kalıcılığı `chat_messages` tablosundan gelir.

Birden fazla backend instance'ı veya yüksek mesaj hacmi gerektiğinde:

1. STOMP broker relay ile RabbitMQ gibi ortak bir broker'a geçiş değerlendirilebilir.
2. Tüm instance'ların aynı broker'a bağlandığı ve kullanıcı destination'larının korunabildiği doğrulanmalıdır.
3. Çevrimiçi durumu için Redis gibi ortak ve TTL/heartbeat destekli bir store tasarlanmalıdır.
4. Bağlantı kesilmesi, yeniden bağlanma, tekrar teslim ve yinelenen mesaj senaryoları test edilmelidir.

Bu ölçekleme bileşenleri mevcut uygulamada kurulu değildir.
