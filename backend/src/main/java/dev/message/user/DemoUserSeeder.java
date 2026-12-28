package dev.message.user;

import dev.message.chat.Chat;
import dev.message.chat.ChatMessage;
import dev.message.chat.ChatMessageRepository;
import dev.message.chat.ChatRepository;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

@Configuration
@ConditionalOnProperty(name = "app.seed-demo-users", havingValue = "true")
public class DemoUserSeeder {

    @Bean
    ApplicationRunner seedDemoUsers(
            UserRepository users,
            ChatRepository chats,
            ChatMessageRepository messages,
            PasswordEncoder passwordEncoder,
            PlatformTransactionManager transactionManager) {
        TransactionTemplate transaction = new TransactionTemplate(transactionManager);
        return args -> transaction.executeWithoutResult(status ->
                seedDemoData(users, chats, messages, passwordEncoder));
    }

    void seedDemoData(
            UserRepository users,
            ChatRepository chats,
            ChatMessageRepository messages,
            PasswordEncoder passwordEncoder) {
        AppUser ayse = seedUser(users, passwordEncoder, "ayse_yilmaz", "Ayşe Yılmaz");
        AppUser mehmet = seedUser(users, passwordEncoder, "mehmet_kaya", "Mehmet Kaya");
        AppUser zeynep = seedUser(users, passwordEncoder, "zeynep_demir", "Zeynep Demir");
        AppUser can = seedUser(users, passwordEncoder, "can_arslan", "Can Arslan");

        AppUser first = ayse.getId() < mehmet.getId() ? ayse : mehmet;
        AppUser second = first == ayse ? mehmet : ayse;
        Chat chat = chats.findByUserOneIdAndUserTwoIdAndGroupChatFalse(first.getId(), second.getId())
                .orElseGet(() -> chats.save(new Chat(first, second)));

        List<ChatMessage> existingMessages = messages.findByChatIdOrderByIdAsc(chat.getId());
        List<SeedLine> previousSeed = List.of(
                new SeedLine(true, "Selam Mehmet, nasılsın?"),
                new SeedLine(false, "İyiyim, teşekkür ederim! Sen nasılsın?"),
                new SeedLine(true, "Ben de iyiyim. Hafta sonu kahve içelim mi?"),
                new SeedLine(false, "Harika olur, cumartesi öğleden sonra uygun musun?"),
                new SeedLine(true, "Uygunum, güzel bir yerde buluşalım ☕"),
                new SeedLine(false, "Anlaştık, cumartesi görüşürüz!"));
        List<SeedLine> conversation = new java.util.ArrayList<>(List.of(
                new SeedLine(true, "Selam Mehmet, nasılsın? Uzun zamandır doğru düzgün konuşamadık."),
                new SeedLine(false, "Selam Ayşe! İyiyim, teşekkür ederim. İşler biraz yoğundu, sen nasılsın?"),
                new SeedLine(true, "Ben de iyiyim. Bu hafta sonu biraz dinlenmeye çalışacağım."),
                new SeedLine(false, "İyi fikir, bu aralar herkesin biraz nefes almaya ihtiyacı var gibi."),
                new SeedLine(true, "Kesinlikle. Cumartesi güzel bir yerde kahve içmeye ne dersin?"),
                new SeedLine(false, "Harika olur! Hava da güzel olacakmış, açık havada oturabiliriz."),
                new SeedLine(true, "Aklımda birkaç yer var. Sahildeki yeni kafeyi duydun mu?"),
                new SeedLine(false, "Evet, arkadaşım geçen hafta gitmiş. Kahveleri ve tatlıları güzelmiş."),
                new SeedLine(true, "O zaman orayı deneyelim. Kalabalık olursa yakınlarda başka yerler de var."),
                new SeedLine(false, "Tamamdır. Saat kaç gibi buluşmak sana uyar?"),
                new SeedLine(true, "Öğleden sonra daha rahat olur. İki buçuk gibi nasıl?"),
                new SeedLine(false, "Benim için uygun. Önce biraz yürüyüş yapıp sonra kahve içebiliriz."),
                new SeedLine(true, "Güzel fikir, sahil yolu bu mevsimde çok keyifli oluyor."),
                new SeedLine(false, "Aynen, geçen gittiğimde gün batımına yakın çok güzeldi."),
                new SeedLine(true, "Fotoğraf çekmek için de güzel bir ışık olur o saatlerde."),
                new SeedLine(false, "Fotoğraf makinesini de getireyim o zaman. Birkaç kare çekeriz."),
                new SeedLine(true, "Getir tabii, ben de telefonumu şarj ederim 🙂"),
                new SeedLine(false, "Bu arada kafeye gitmeden önce bir şeyler yemeyi düşünür müsün?"),
                new SeedLine(true, "Çok ağır olmayan bir şey olabilir. Orada sandviç de varmış sanırım."),
                new SeedLine(false, "Evet, menüsüne baktım. Vejetaryen seçenekleri de varmış."),
                new SeedLine(true, "Harika, seçenek olması iyi. Rezervasyon gerekiyor mu acaba?"),
                new SeedLine(false, "İnternette rezervasyon almıyorlar yazıyor ama erken gidersek yer buluruz."),
                new SeedLine(true, "O zaman buluşma saatini üçe çekelim, daha garanti olur."),
                new SeedLine(false, "Olur, üçte orada buluşalım. Konumu bana gönderir misin?"),
                new SeedLine(true, "Tabii, şimdi haritadan bulup gönderiyorum. Sahil girişinin hemen yanında."),
                new SeedLine(false, "Buldum, ulaşımı da kolay görünüyor. Ben otobüsle geleceğim."),
                new SeedLine(true, "Ben de metrodan sonra kısa bir yürüyüş yaparım."),
                new SeedLine(false, "Süper. Hava değişirse diye bir de içeride oturma alanı varmış."),
                new SeedLine(true, "İyiymiş, o zaman planımız garanti. Cumartesi görüşürüz!"),
                new SeedLine(false, "Görüşürüz Ayşe, şimdiden sabırsızlanıyorum."),
                new SeedLine(true, "Ben de! Bu hafta sana yeni okuduğum kitabı da getiririm."),
                new SeedLine(false, "Kitabın adı neydi? Geçen konuştuğumuz yazarın kitabı mı?"),
                new SeedLine(true, "Evet, aynı yazar. İlk bölümleri çok akıcı, senin de seveceğini düşünüyorum."),
                new SeedLine(false, "Merak ettim şimdi. Ben de sana dinlediğim podcast'i önereceğim."),
                new SeedLine(true, "Anlaştık, birbirimize yeni şeyler önermiş oluruz."),
                new SeedLine(false, "Cumartesi için alarm kuruyorum, son dakika ertelemesi yok 🙂"),
                new SeedLine(true, "Söz, ben de ajandama ekledim. Cumartesi saat üçte kahve!"),
                new SeedLine(false, "Harika, o zaman cumartesi görüşmek üzere. İyi akşamlar!"),
                new SeedLine(true, "İyi akşamlar Mehmet, kendine iyi bak!")));
        appendExtendedConversation(conversation);

        if (existingMessages.size() == previousSeed.size()
                && matchesSeedPrefix(existingMessages, previousSeed, ayse, mehmet)) {
            messages.deleteAll(existingMessages);
            existingMessages = List.of();
        }

        if (existingMessages.size() < conversation.size()
                && matchesSeedPrefix(existingMessages, conversation, ayse, mehmet)) {
            Instant nextMessageAt = existingMessages.isEmpty()
                    ? Instant.now().minus(Duration.ofDays(3))
                    : existingMessages.get(existingMessages.size() - 1).getSentAt().plus(Duration.ofMinutes(18));
            List<ChatMessage> missingMessages = new java.util.ArrayList<>();
            for (int index = existingMessages.size(); index < conversation.size(); index++) {
                SeedLine line = conversation.get(index);
                missingMessages.add(new ChatMessage(
                        chat,
                        line.fromAyse() ? ayse : mehmet,
                        line.content(),
                        nextMessageAt.plus(Duration.ofMinutes((index - existingMessages.size()) * 18L))));
            }
            messages.saveAll(missingMessages);
        }

        seedGroupConversation(chats, messages, ayse, mehmet, zeynep, can);
    }

    private void seedGroupConversation(
            ChatRepository chats,
            ChatMessageRepository messages,
            AppUser ayse,
            AppUser mehmet,
            AppUser zeynep,
            AppUser can) {
        String groupName = "Hafta Sonu Ekibi";
        List<AppUser> participants = List.of(ayse, mehmet, zeynep, can);
        Chat group = chats.findFirstByGroupChatTrueAndChatName(groupName).orElse(null);
        if (group == null) {
            List<AppUser> ordered = participants.stream()
                    .sorted(java.util.Comparator.comparing(AppUser::getId))
                    .toList();
            group = chats.save(new Chat(ordered.get(0), ordered.get(1), groupName, participants, ayse));
            group.setGroupVisibility("GLOBAL");
        } else if (!group.isGroupChat()
                || !group.getParticipants().stream().map(AppUser::getUsername).collect(java.util.stream.Collectors.toSet())
                        .equals(participants.stream().map(AppUser::getUsername).collect(java.util.stream.Collectors.toSet()))) {
            return;
        }
        group.setGroupVisibility("GLOBAL");

        List<GroupSeedLine> conversation = List.of(
                new GroupSeedLine(ayse, "Herkese selam! Hafta sonu için bir plan yapalım mı?"),
                new GroupSeedLine(mehmet, "Selam! Cumartesi hava güzel görünüyor, dışarı çıkabiliriz."),
                new GroupSeedLine(zeynep, "Ben de varım. Sahilde yürüyüş yapıp sonra kahve içmek nasıl?"),
                new GroupSeedLine(can, "Güzel fikir. Ben yeni açılan kafeyi merak ediyordum zaten."),
                new GroupSeedLine(ayse, "Önce sahilde buluşalım, yürüyüşten sonra karar veririz."),
                new GroupSeedLine(mehmet, "Saat kaç uygun olur? Öğleden sonra çok kalabalıklaşabiliyor."),
                new GroupSeedLine(zeynep, "On bir gibi buluşsak hem sakin olur hem de acele etmeyiz."),
                new GroupSeedLine(can, "Bana uyar. Metro çıkışında buluşalım mı?"),
                new GroupSeedLine(ayse, "Olur, herkes için kolay bir nokta. Konumu birazdan gönderirim."),
                new GroupSeedLine(mehmet, "Ben termos getiririm, yürüyüş sırasında çay içeriz 🙂"),
                new GroupSeedLine(zeynep, "Harika, ben de ufak atıştırmalık bir şeyler hazırlarım."),
                new GroupSeedLine(can, "Ben fotoğraf makinesini alayım, sahilde güzel kareler çıkar."),
                new GroupSeedLine(ayse, "Plan tamam gibi. Hava değişirse kapalı bir mekâna geçeriz."),
                new GroupSeedLine(mehmet, "Yağmur ihtimali düşük ama yine de sabah kontrol ederiz."),
                new GroupSeedLine(zeynep, "Kahve için şu yeni yeri kaydettim, menüsü de güzel görünüyor."),
                new GroupSeedLine(can, "Baktım, tatlıları da iyiymiş. Yürüyüş sonrası ödülümüz olur."),
                new GroupSeedLine(ayse, "Anlaştık! Cumartesi saat 11'de metro çıkışında buluşuyoruz."),
                new GroupSeedLine(mehmet, "Takvime ekledim. Geç kalan kahveyi ısmarlar 😄"),
                new GroupSeedLine(zeynep, "Bu kuralı kabul ediyorum ama ben dakik olurum."),
                new GroupSeedLine(can, "Ben de alarm kurayım, kahveyi kaçırmak istemem."),
                new GroupSeedLine(ayse, "Güzel, o zaman herkese iyi akşamlar. Cumartesi görüşürüz!"),
                new GroupSeedLine(mehmet, "Görüşürüz, şimdiden güzel plan oldu."),
                new GroupSeedLine(zeynep, "İyi akşamlar herkese!"),
                new GroupSeedLine(can, "Görüşmek üzere 👋"));

        List<ChatMessage> existing = messages.findByChatIdOrderByIdAsc(group.getId());
        if (existing.size() > conversation.size()) {
            return;
        }
        for (int index = 0; index < existing.size(); index++) {
            GroupSeedLine expected = conversation.get(index);
            ChatMessage actual = existing.get(index);
            if (!actual.getContent().equals(expected.content())
                    || !actual.getSender().getUsername().equals(expected.sender().getUsername())) {
                return;
            }
        }
        if (existing.size() == conversation.size()) {
            return;
        }

        Instant nextMessageAt = existing.isEmpty()
                ? Instant.now().minus(Duration.ofDays(1))
                : existing.get(existing.size() - 1).getSentAt().plus(Duration.ofMinutes(7));
        List<ChatMessage> missing = new java.util.ArrayList<>();
        for (int index = existing.size(); index < conversation.size(); index++) {
            GroupSeedLine line = conversation.get(index);
            missing.add(new ChatMessage(
                    group,
                    line.sender(),
                    line.content(),
                    nextMessageAt.plus(Duration.ofMinutes((index - existing.size()) * 7L))));
        }
        messages.saveAll(missing);
    }

    private void appendExtendedConversation(List<SeedLine> conversation) {
        addExchange(conversation, "Mehmet, hafta sonundan sonra sahilde yürüyüşe çıkmak ister misin?", "Olur, iş çıkışı biraz hava almak iyi gelir. Hangi gün düşünüyorsun?");
        addExchange(conversation, "Perşembe akşamı bana uyuyor. Yağmur yağmazsa gün batımına doğru buluşabiliriz.", "Güzel plan. Yanıma ince bir ceket alırım, akşamları serinliyor.");
        addExchange(conversation, "Ben de alırım. Geçen sefer sahil yolunda yeni bir kitapçı fark ettim.", "Öyle mi? Küçük, bağımsız kitapçıları gezmeyi seviyorum. Adını hatırlıyor musun?");
        addExchange(conversation, "Sanırım Mavi Sayfa'ydı. Vitrininde eski baskı romanlar vardı, çok hoş görünüyordu.", "Tam benim seveceğim türden bir yer. Yürüyüşten sonra uğrayalım mı?");
        addExchange(conversation, "Evet, kapanmadan yetişirsek kısa bir göz atarız. Belki birbirimize kitap seçeriz.", "Anlaştık. Ben de son zamanlarda okuyup sevdiğim bir kitabı sana getiririm.");
        addExchange(conversation, "Harika, ben de yarım bıraktığım romanı bitirmeye çalışıyorum. Sonu çok merak ettirdi.", "Kitabın adı neydi? Geçen konuştuğumuz yazarı mı okuyorsun?");
        addExchange(conversation, "Evet, bu kez başka bir kitabı. Karakterleri çok gerçekçi yazmış, sanki tanıyormuşum gibi.", "Böyle kitaplar insanı içine çekiyor. Bitirince kısa bir yorumunu anlatırsın.");
        addExchange(conversation, "Tabii. Perşembe için saat altı buçuk iyi mi? Ofisten çıkınca doğrudan gelirim.", "Bana uyar, ben de altı buçukta sahil girişinde olurum. Görüşürüz!");

        addExchange(conversation, "Bu arada geçen hafta önerdiğin podcast'in birkaç bölümünü dinledim.", "Beğenmene sevindim. En çok hangi bölüm ilgini çekti?");
        addExchange(conversation, "Şehirlerin nasıl değiştiğini anlattıkları bölüm çok güzeldi. Eski fotoğraflarla karşılaştırmaları etkileyiciydi.", "Ben de o bölümü sevmiştim. Yaşadığımız yerlerin hikâyelerini öğrenmek hoşuma gidiyor.");
        addExchange(conversation, "Aynen, her gün geçtiğimiz sokakların bile bilmediğimiz bir geçmişi varmış.", "Kesinlikle. Bir bölümde bizim sahil semtinden de bahsetmişlerdi, duydun mu?");
        addExchange(conversation, "Henüz ona gelmedim. Hangi bölümdeydi, listeye ekleyeyim.", "On ikinci bölüm. Eski vapur iskelesinin nasıl yapıldığını anlatıyorlar.");
        addExchange(conversation, "Bu akşam dinlerim. Akşam yürüyüşlerinde kulaklıkla podcast dinlemek iyi oluyor.", "Ben de genelde bulaşık yıkarken dinliyorum, zaman daha hızlı geçiyor.");
        addExchange(conversation, "Güzel yöntemmiş. Yalnız bazen konuya dalıp mutfakta ne yaptığımı unutuyorum.", "Benim de başıma geliyor. Bir keresinde çayı koyup suyu kaynatmayı unutmuşum 🙂");
        addExchange(conversation, "Ben geçen gün market listemi evde bırakıp markete gittim, aklımda tutarım sandım.", "Sonra her zamanki şeyleri mi aldın, yoksa tamamen farklı bir alışveriş mi oldu?");
        addExchange(conversation, "İkisi de oldu. Listeyi hatırladığım kadarıyla tamamladım ama eve gereksiz atıştırmalıklarla döndüm.", "Bence bu da küçük bir ödül sayılır. Podcast bölümünü dinleyince fikrini söyle.");

        addExchange(conversation, "Bu ay biraz daha düzenli hareket etmeye çalışıyorum. Sen yürüyüşlere devam ediyor musun?", "Evet, haftada birkaç gün kısa yürüyüş yapıyorum. Düzenli olunca enerjim artıyor.");
        addExchange(conversation, "Ben de spor salonuna yazılmak yerine önce evde esneme hareketleriyle başlamak istiyorum.", "İyi fikir. Birden yoğun bir programa başlamak yerine küçük alışkanlıklar daha sürdürülebilir.");
        addExchange(conversation, "Geçen gün kısa bir başlangıç videosu buldum, yaklaşık on beş dakika sürüyor.", "On beş dakika kulağa yapılabilir geliyor. Her gün aynı saatte denemeyi düşünüyor musun?");
        addExchange(conversation, "Sabahları zor olabilir ama işten önce üç gün deneyeceğim. Alarmı biraz erkene kurarım.", "Kendini çok zorlamadan başla. İlk hafta sadece alışmak bile güzel bir hedef.");
        addExchange(conversation, "Haklısın. Bir gün kaçırınca tamamen bırakma alışkanlığım var, onu değiştirmem lazım.", "Bir günü kaçırmak sorun değil; ertesi gün kaldığın yerden dönmek önemli.");
        addExchange(conversation, "Bunu not aldım. Belki takvimde yaptığım günleri işaretlerim, ilerlemeyi görmek motive eder.", "Ben de su içmeyi takip etmek için öyle yapmıştım. Basit bir çizelge işe yarıyor.");
        addExchange(conversation, "Güzel öneri. Sen su hedefini nasıl belirlemiştin?", "Önce yanıma bir şişe aldım ve gün içinde birkaç kez doldurdum, saymak daha kolay oldu.");
        addExchange(conversation, "Ben de masama şişe koyayım. Bu hafta küçük egzersiz ve su hedefiyle başlayacağım.", "Harika, haftaya nasıl gittiğini konuşuruz. Birbirimizi motive ederiz.");

        addExchange(conversation, "Evde yeni bir tarif denemek istiyorum. Son zamanlarda yaptığın güzel bir yemek var mı?", "Geçen hafta fırında sebzeli makarna yaptım, hazırlaması düşündüğümden kolaydı.");
        addExchange(conversation, "Kulağa çok iyi geliyor. Sosunu kendin mi hazırladın, yoksa hazır sos mu kullandın?", "Domates, sarımsak ve biraz zeytinyağıyla kendim yaptım. Üstüne az peynir ekledim.");
        addExchange(conversation, "Tarifini bana gönderir misin? Hafta sonu pazardan taze sebze alabilirim.", "Tabii, akşam ölçüleri yazıp yollarım. Sebzeleri çok küçük doğramamaya dikkat et.");
        addExchange(conversation, "Not ettim. Makarna olarak kısa olanlardan mı kullandın?", "Evet, kalem makarna kullandım. Ama evde ne varsa onunla da güzel olur.");
        addExchange(conversation, "Ben biraz acı seviyorum, içine pul biber eklesem tadını bozar mı?", "Hiç bozmaz, ben de az pul biber koymuştum. İstersen servis ederken ayrıca ekle.");
        addExchange(conversation, "Öyle yapayım. Yanına salata da hazırlasam yeterince doyurucu olur sanırım.", "Kesinlikle, roka ve limonla basit bir salata çok yakışır.");
        addExchange(conversation, "Rokayı severim. Pazardan alırken olgun domates de bulursam salataya eklerim.", "Güzel olur. Pazara erken gidersen daha taze ürün bulma ihtimalin yüksek.");
        addExchange(conversation, "Cumartesi sabahı uğramayı planlıyorum. Deneyince sana fotoğrafını gönderirim.", "Merakla bekliyorum. Tarifin işe yarayacağına eminim, afiyet olsun şimdiden!");

        addExchange(conversation, "İş yerinde gelecek hafta yeni bir projeye başlayacakmışız, biraz heyecanlıyım.", "Hayırlı olsun! Konusu belli oldu mu, yoksa ekip toplantısında mı açıklayacaklar?");
        addExchange(conversation, "Konusu belli: müşteri destek sürecini sadeleştireceğiz. İlk kez bu kadar farklı ekiplerle çalışacağım.", "Güzel deneyim olur. Başta görevleri ve beklentileri netleştirmek işini kolaylaştırır.");
        addExchange(conversation, "Ben de ilk toplantıda herkesin sorumluluklarını ve teslim tarihlerini not alacağım.", "Aynen, ortak bir belge tutarsanız sonradan kararları bulmak da kolay olur.");
        addExchange(conversation, "Öyle yapmayı düşünüyorum. Biraz çekiniyorum çünkü sunum da yapmam gerekebilir.", "Hazırlık için önceden küçük bir taslak çıkar. Her şeyi ezberlemek zorunda değilsin.");
        addExchange(conversation, "Sunumda en çok giriş kısmında heyecanlanıyorum, sonrasında rahatlıyorum.", "O zaman açılış cümlelerini birkaç kez prova et. İlk dakikayı aşınca devamı geliyor.");
        addExchange(conversation, "İyi tavsiye. Bir arkadaşım da deneme sunumu dinleyebileceğini söyledi.", "Harika, tanıdık birine anlatmak gerçek toplantıdan önce iyi pratik olur.");
        addExchange(conversation, "Pazar akşamı ona anlatacağım. Sorularını da duymak faydalı olabilir.", "Kesinlikle. Anlaşılmayan bir yer varsa ekipte de soru gelebilir, önceden fark edersin.");
        addExchange(conversation, "Desteğin için sağ ol. Toplantıdan sonra nasıl geçtiğini sana anlatırım.", "Ne demek, eminim güzel geçecek. Gerektiğinde yardımcı olurum.");

        addExchange(conversation, "Geçen hafta sonu kısa bir şehir dışı gezisi yaptım, uzun zamandır iyi gelmemişti.", "Nereye gittin? Fotoğraflarında ormanlık bir yer görmüştüm.");
        addExchange(conversation, "Sapanca tarafına gittik. Sabah erken çıkınca yollar sakindi, kahvaltıyı göl kenarında yaptık.", "Çok güzelmiş. Kalabalık mıydı, hafta sonu genelde yoğun oluyor diye biliyorum.");
        addExchange(conversation, "Öğlene doğru kalabalıklaştı ama yürüyüş parkurunda daha sakin bir bölüm bulduk.", "Parkur uzun muydu? Ben de rahat tempoda yürüyebileceğim bir rota arıyorum.");
        addExchange(conversation, "Yaklaşık bir saat sürdü, zeminin çoğu kolaydı. Sadece son kısım biraz yokuşluydu.", "Bu tam bana göre. Yanında su ve atıştırmalık götürmek iyi olur mu?");
        addExchange(conversation, "Evet, özellikle su iyi oldu. Yol üstünde çeşme vardı ama her zaman açık olmayabilir.", "Not aldım. Ulaşım için araç mı kullandınız, toplu taşımayla da gidiliyor mu?");
        addExchange(conversation, "Biz araçla gittik ama otobüs seferleri de varmış. Saatleri önceden kontrol etmek gerekiyor.", "Bir gün birlikte gitsek güzel olur. Hava ısınınca planlayabiliriz.");
        addExchange(conversation, "Olur, baharda ağaçlar yeşerince daha da güzeldir. Birkaç hafta önceden karar veririz.", "Anlaştık. Ben de uygun rotaları araştırırım, çok zor olmayan bir tane seçeriz.");
        addExchange(conversation, "Harika. Bir dahaki buluşmamızda haritaya bakar, gün ve ulaşımı birlikte netleştiririz.", "Tamamdır, doğa yürüyüşü planımız da oldu. Güzel bir hafta sonu olacak.");

        addExchange(conversation, "Son zamanlarda akşamları telefona fazla baktığımı fark ettim, biraz azaltmak istiyorum.", "Ben de benzer durumdayım. Özellikle yatmadan önce ekranı bırakmak zor olabiliyor.");
        addExchange(conversation, "Telefonu başka odada şarj etmeyi deneyeceğim. Alarm için küçük bir saatim var zaten.", "İyi yöntem. Ben de bildirimleri kapatınca daha az kontrol ettiğimi fark ettim.");
        addExchange(conversation, "Bildirimleri tamamen kapatmak istemiyorum ama sosyal uygulamaları sessize alabilirim.", "Acil bildirimleri açık bırakıp diğerlerini belirli saatlerde kontrol edebilirsin.");
        addExchange(conversation, "Belki akşam yediden sonra uygulamalara bakmam. İlk birkaç gün alışmak zor olur.", "Başlangıçta zor gelebilir. Yerine kitap okumak gibi kolay bir şey koymak işe yarıyor.");
        addExchange(conversation, "Komodinin üstünde başlamadığım bir kitap var, tam zamanı olabilir.", "Güzel. Bir bölüm okuyup sonra bırakmak bile ekrana bakmaktan iyi hissettirir.");
        addExchange(conversation, "Bir de sabah uyanınca hemen telefona uzanıyorum, o alışkanlığı da yavaşça değiştireyim.", "Önce perdeyi açıp biraz su içmek gibi basit bir rutin oluşturabilirsin.");
        addExchange(conversation, "Bunu deneyebilirim. Sabahları acele etmeyince günüm de daha sakin başlıyor.", "Küçük değişiklikler birikince fark yaratıyor. Nasıl gittiğini merak ediyorum.");
        addExchange(conversation, "Haftaya konuşuruz, birbirimize nasıl gittiğini sorarız. Belki beraber takip ederiz.", "Olur, telefonsuz akşamlar için küçük bir meydan okuma başlatalım 🙂");

        addExchange(conversation, "Yakınlarda hafta sonu küçük bir tasarım pazarı kurulacakmış, ilgini çeker mi?", "Evet, el yapımı ürünlere bakmayı seviyorum. Nerede kuruluyormuş?");
        addExchange(conversation, "Kültür merkezinin bahçesinde. Yerel sanatçılar ve birkaç seramik atölyesi katılacakmış.", "Seramik standlarına özellikle bakmak isterim. Belki yeni bir kahve fincanı bulurum.");
        addExchange(conversation, "Ben de baskı ve illüstrasyon masalarını merak ediyorum. Evin duvarına bir şey arıyorum.", "Güzel fikir. Büyük bir şey almadan önce ölçüleri telefona kaydet, sonra karşılaştırırsın.");
        addExchange(conversation, "Ölçüleri alırım. Renk olarak açık tonlar düşünüyorum, salon çok karanlık görünmesin.", "Mavi veya yeşilin yumuşak tonları güzel durabilir. Çerçeveyi de orada bulabilirsin.");
        addExchange(conversation, "Önce birkaç standı gezip karar veririm. Kalabalık olursa kahve molası veririz.", "Kesinlikle, bahçede oturma alanı da varmış. Hava iyiyse keyifli olur.");
        addExchange(conversation, "Cumartesi öğleden sonra programın uygun mu? İki gibi buluşabiliriz.", "Uygun, pazar sabahı başka planım var ama cumartesi tamamen boşum.");
        addExchange(conversation, "O zaman iki buçukta kültür merkezinin ana kapısında buluşalım.", "Tamamdır, adresi takvime ekledim. Ulaşımı da akşam kontrol ederim.");
        addExchange(conversation, "Ben de etkinlik sayfasını gönderirim, katılımcı listesini birlikte inceleriz.", "Süper. Bu hafta sonu için planımız belli oldu, görüşmek üzere!");

        addExchange(conversation, "Hafta içi dinlemek için birkaç yeni müzik albümü arıyorum, son zamanlarda ne dinliyorsun?", "İşe giderken sakin listeler dinliyorum. Son keşfim akustik bir grup oldu.");
        addExchange(conversation, "Grubun adını yazar mısın? Akustik parçalar yürüyüşte iyi gidiyor.", "Tabii, adı Kıyı. Canlı kayıtlarını da bulabilirsin, stüdyo kayıtlarından daha sıcak.");
        addExchange(conversation, "Akşam bakarım. Ben de eski favorilerimden bir çalma listesi hazırladım.", "Bazen eski şarkılara dönmek iyi geliyor. Listeyi paylaşmak ister misin?");
        addExchange(conversation, "Gönderiyorum şimdi. İçinde biraz caz, biraz da eski Türkçe pop var.", "Dinledim, geçişleri çok güzel olmuş. Özellikle ikinci parçayı uzun zamandır arıyordum.");
        addExchange(conversation, "Sevmene sevindim. Onu bir film müziğinde duymuştum ama filmi hatırlayamıyorum.", "Ben de melodiyi tanıdık buldum. Belki hafta sonu bulup filmin adını çıkarırız.");
        addExchange(conversation, "Olur, beraber izlemek için de güzel bir bahane. Çok uzun olmayan bir şey seçelim.", "Anlaştık. Ben birkaç seçenek bulup sana yollarım, sen de içinden seçersin.");
        addExchange(conversation, "Filmden önce müzik pazarına uğrayacağız, sonra akşam evde izleriz.", "Güzel bir cumartesi programı oldu. Arada yemek için de kolay bir şey söyleriz.");
        addExchange(conversation, "Aynen, yorulmadan dolu dolu geçer. Seçenekleri bekliyorum, iyi geceler!", "Ben de gönderirim. İyi geceler Ayşe, güzel bir hafta olsun!");

        addExchange(conversation, "Geçen gün masa lambam bozuldu, çalışma köşemi biraz yenilemek istiyorum.", "Üzüldüm. Tamir edilebilir mi, yoksa yenisini mi almayı düşünüyorsun?");
        addExchange(conversation, "Önce ampulünü değiştireceğim. Olmazsa daha az yer kaplayan ayarlanabilir bir lamba bakarım.", "Işığın rengini değiştirebilen modeller rahat oluyor, akşam gözünü daha az yorabilir.");
        addExchange(conversation, "Doğru, beyaz ışıkta uzun süre çalışınca başım ağrıyor. Sıcak ışık daha iyi olabilir.", "Bazılarında parlaklık ayarı da var. Okurken güçlü, dinlenirken yumuşak kullanırsın.");
        addExchange(conversation, "Masanın ölçüsünü almam lazım, geniş tabanlı bir şey sığmayabilir.", "Kelepçeli modeller de var, masanın kenarına takılıyor ve alan bırakıyor.");
        addExchange(conversation, "Güzelmiş, ama masaya zarar vermemesi için alt kısmına bakarım.", "Evet, yumuşak koruması olanı seç. İnce masalarda sıkıştırma gücü önemli.");
        addExchange(conversation, "Alışverişe çıkmadan önce birkaç yorum okuyacağım, sadece görüntüsüne göre seçmeyeyim.", "Aynen, özellikle ışık titremesi ve garanti yorumlarına dikkat etmek iyi olur.");
        addExchange(conversation, "Teşekkürler, bu hafta sonu pazara giderken mağazalara da bakabilirim.", "İstersen beraber bakarız. Ben de ev için küçük bir masa saati arıyorum.");
        addExchange(conversation, "Olur, iki ihtiyacımız da çıkar. Bulduğum modelleri sana önceden yollarım.", "Anlaştık, hem alışverişi halleder hem de kahve içeriz. Haberleşiriz!");

        addExchange(conversation, "Bu aralar eski fotoğrafları düzenliyorum, ne kadar çok birikmiş şaşırdım.", "Ben de telefonumdakileri yedeklemeyi erteliyorum. Bir gün oturup hepsini ayıklamak lazım.");
        addExchange(conversation, "Önce benzer olanları sildim, sonra albümlere göre ayırmaya başladım.", "Yıllara göre klasörlemek kolay bulunmasını sağlar. Önemli olanları ayrıca yedekle.");
        addExchange(conversation, "Buluta yedekliyorum ama bir kopyayı harici diskte tutmak da mantıklı.", "Kesinlikle, tek yerde saklamak riskli. Diski arada bağlayıp güncellemek yeterli.");
        addExchange(conversation, "Bazı fotoğrafların tarihleri yanlış görünüyor, onları düzeltmek zaman alacak.", "Hepsini düzeltmek zorunda değilsin. En sevdiğin albümlere öncelik ver.");
        addExchange(conversation, "Haklısın, yoksa bu iş hiç bitmez. Önce geçen yazın fotoğraflarını tamamlayayım.", "Oradan güzel kareler çıkmıştı. Sahildeki gün batımı fotoğrafın çok iyiydi.");
        addExchange(conversation, "Onu basmayı düşünüyorum, küçük bir çerçeveye koyup masama yerleştiririm.", "Güzel fikir. Mat kâğıt mı parlak kâğıt mı daha hoş olur sence?");
        addExchange(conversation, "Parlak kâğıtta renkler canlı ama mat olan daha sade duruyor, onu tercih edeceğim.", "Çalışma köşene daha uygun olur. Baskıdan önce çözünürlüğünü kontrol etmeyi unutma.");
        addExchange(conversation, "Kontrol ederim. Hafta sonu seçtiğim birkaç fotoğrafı sana da gösteririm.", "Seve seve bakarım. Belki beraber küçük bir albüm hazırlamaya başlarız.");

        addExchange(conversation, "Bu hafta ailemi ziyaret edeceğim, uzun süredir aynı sofrada buluşamamıştık.", "Ne güzel, hep birlikte olunca zamanın nasıl geçtiği anlaşılmıyor.");
        addExchange(conversation, "Annem benden sevdiğim tatlıyı yapmamı istedi, tarifini bulmaya çalışıyorum.", "Hangi tatlı? Belki bende ölçüleri vardır, geçen ay yapmıştım.");
        addExchange(conversation, "Limonlu kek düşünüyorum. İçi yumuşak olsun istiyorum ama fazla şekerli olmasın.", "Limon kabuğunu hamura ekle, suyunu da azar azar koy. Fazlası keki yoğunlaştırabilir.");
        addExchange(conversation, "Bunu not aldım. Yoğurt ekleyince daha yumuşak olduğunu okudum, doğru mu?", "Evet, az miktar yoğurt güzel sonuç veriyor. Malzemelerin oda sıcaklığında olması da önemli.");
        addExchange(conversation, "Ben genelde sabırsızlanıp soğuk yumurtayla başlıyorum, bu kez önceden çıkarırım.", "Küçük detay ama dokuyu gerçekten değiştiriyor. Fırını da önceden ısıt.");
        addExchange(conversation, "Üstüne ince bir limon sosu hazırlasam ağır olur mu?", "Şekerini az tutarsan güzel olur. Kek soğuduktan sonra dökersen daha iyi tutar.");
        addExchange(conversation, "Tamam, pazar sabahı hazırlayıp öğleden sonra götürürüm. Ev kokusu bile güzel olacak.", "Şimdiden afiyet olsun. Sonucu merak ettim, bir dilim de benim için ayır 🙂");
        addExchange(conversation, "Anlaştık, fotoğrafını gönderirim. Tarif işe yararsa sana da tam ölçüleri yazarım.", "Harika, ben de kendi tarifimle karşılaştırırım. Ailene iyi ziyaretler!");

        addExchange(conversation, "Takvimimi biraz toparladım, bazı işleri sürekli son ana bıraktığımı fark ettim.", "Ben de öyleyim. Büyük işleri küçük parçalara bölünce başlamak daha kolay oluyor.");
        addExchange(conversation, "Bu hafta raporu üç parçaya ayırdım ve her birine ayrı zaman koydum.", "Güzel. Aralara kısa molalar da eklersen günün sonunda daha az yorulursun.");
        addExchange(conversation, "Molalarda telefona bakmamaya çalışacağım, yoksa on dakika yarım saate çıkıyor.", "Ben mutfağa gidip su alıyorum ya da pencereden biraz dışarı bakıyorum.");
        addExchange(conversation, "Kısa yürümek de iyi olabilir. Bütün gün oturunca akşam sırtım tutuluyor.", "Kesinlikle, saat başı ayağa kalkmak bile fark ediyor. Ben masamın yanına not koydum.");
        addExchange(conversation, "Ben de bilgisayara hatırlatıcı kurarım. Bildirim sesi rahatsız ederse sessize alırım.", "Ben titreşim kullanıyorum, toplantı sırasında da dikkat dağıtmıyor.");
        addExchange(conversation, "İşleri bitince ertesi gün için üç öncelik yazmayı da deneyeceğim.", "Bu yöntem sabah neye başlayacağını düşünme yükünü azaltıyor.");
        addExchange(conversation, "Güzel, ama listeye on şey yazıp kendimi bunaltmamaya dikkat edeceğim.", "Aynen, üç gerçekçi öncelik yeter. Diğerleri kalırsa bonus olur.");
        addExchange(conversation, "Bu hafta bir deneyelim, pazar günü nasıl hissettirdiğini konuşuruz.", "Olur. İyi plan yapınca hafta sonu da daha rahat geçiyor.");

        addExchange(conversation, "Mahalledeki parka yeni banklar koymuşlar, dün akşam fark ettim.", "Ne güzel, yürüyüş rotasına kısa bir mola yeri eklenmiş oldu.");
        addExchange(conversation, "Evet, bir de çocuklar için küçük bir kitap değişim dolabı varmış.", "Gerçekten mi? İçine kitap bırakıp başka bir kitap almak serbest mi?");
        addExchange(conversation, "Öyle yazıyordu. Evde okuyup bitirdiğim birkaç roman var, götürebilirim.", "Çok güzel fikir. Ben de birkaç öykü kitabı ayırırım.");
        addExchange(conversation, "Hafta sonu parka uğrayınca kuralları daha dikkatli okurum, kitapları temiz poşete koyarım.", "İyi olur. Yağmurdan korunuyor mu diye de bak, dolap açıkta kalıyorsa dikkat etmek lazım.");
        addExchange(conversation, "Küçük bir saçak var gibi görünüyordu. Yine de kitapları kapalı poşette götürürüm.", "Ben de evdeki kitapları gözden geçireyim. Belki bir çocuk kitabı alıp yeğenime götürürüm.");
        addExchange(conversation, "Paylaşım dolapları mahalleyi daha sıcak hissettiriyor, küçük bir dayanışma gibi.", "Aynen, hem kitaplar yeniden okunuyor hem de insanlar yeni şeyler keşfediyor.");
        addExchange(conversation, "Götürdüğüm kitapların içine kısa not bırakmayı düşünüyorum, belki birine güzel gelir.", "Çok hoş olur. Yazarını ve neden sevdiğini yazsan alan kişi de fikir edinir.");
        addExchange(conversation, "Öyle yaparım. Sen de uygun olunca gel, parkta beraber bakarız.", "Memnuniyetle. Bu hafta sonu uygunluğuma bakıp sana haber vereyim.");

        addExchange(conversation, "Geçen hafta hava değişince gardırobu düzenlemem gerektiğini anladım.", "Ben de mevsimlik kıyafetleri çıkardım. Dolapta yer açmak iyi hissettiriyor.");
        addExchange(conversation, "Kullanmadığım birkaç montu ayırdım, bağış için nereye götürebileceğimi araştırıyorum.", "Belediyenin sosyal destek noktaları alıyor olabilir. Yakınındakileri internetten bulabilirsin.");
        addExchange(conversation, "Baktım, iki durak ötede teslim noktası varmış ve hafta içi akşama kadar açık.", "Ulaşımı kolaymış. Temiz ve kullanılabilir durumda olanları kabul ediyorlar mı?");
        addExchange(conversation, "Evet, yıkanmış ve sağlam olması yeterliymiş. Düğmelerini de kontrol edeceğim.", "Ne güzel. Ben de küçülen ama iyi durumdaki kazakları ayırabilirim.");
        addExchange(conversation, "Birlikte götürürüz istersen, sonra yakındaki fırından bir şeyler alırız.", "Olur, cumartesi sabahı erken çıkabiliriz. Öğleden sonra başka işim var.");
        addExchange(conversation, "Saat onda buluşalım mı? Teslim noktası kalabalık olmadan işimizi hallederiz.", "Uygun. Ben kıyafetleri çantaya koyup akşamdan hazırlarım.");
        addExchange(conversation, "Ben de hepsini katlayıp etiketlerim, ayırmaları kolay olur.", "Çok düşüncelisin. Bazen küçük bir yardım gerçekten birinin işini kolaylaştırıyor.");
        addExchange(conversation, "Umarım ihtiyacı olan birine ulaşır. Cumartesi sabahı için haberleşiriz.", "Kesinlikle ulaşır. Şimdiden teşekkürler, iyi akşamlar!");

        addExchange(conversation, "Yeni bir telefon almadan önce mevcut telefonumun pilini değiştirmeyi düşünüyorum.", "Mantıklı, diğer özelliklerinden memnunsan pil değişimi çok daha ekonomik olabilir.");
        addExchange(conversation, "Performansı hâlâ iyi ama gün içinde iki kere şarja takmam gerekiyor.", "Önce pil sağlığına bak. Bazen arka planda çalışan uygulamalar da hızlı tüketiyor.");
        addExchange(conversation, "Pil sağlığı yüzde yetmiş sekiz görünüyor, sanırım gerçekten değişim zamanı gelmiş.", "Evet, o seviyede fark edilir. Yetkili servisten fiyat ve tahmini süre al.");
        addExchange(conversation, "Servis üç gün sürer dedi, o sırada eski telefonumu kullanabilirim.", "Güzel. Gitmeden önce yedek alıp hesaplardan çıkış yapmayı unutma.");
        addExchange(conversation, "Fotoğraf ve mesajların yedeğini bugün kontrol edeceğim. İki adımlı girişleri de ayarlarım.", "İyi düşünmüşsün. Kimlik doğrulama uygulamasını yeni cihaza aktarmak önemli.");
        addExchange(conversation, "Servis sonrası uygulamaları tek tek kurarım, belki gereksiz olanları da temizlerim.", "Telefonu sadeleştirmek de iyi olur. Uzun süredir açmadığın uygulamalar yer kaplıyordur.");
        addExchange(conversation, "Aynen, bildirimleri de gözden geçireceğim. Bazı uygulamalar sürekli uyarı gönderiyor.", "Kullandıklarını açık bırakıp diğerlerini kapat. Dikkat dağıtıcılar azalıyor.");
        addExchange(conversation, "Bu hafta servise bırakayım, sonucu sana yazarım. Yeni telefon almaktan kurtulursam güzel olur.", "Umarım sorunsuz çözülür. Yedekleme ve teslim işlerinde takılırsan haber ver.");

        addExchange(conversation, "Yakınlarda küçük bir fotoğraf sergisi açılmış, afişini metroda gördüm.", "Hangi konudaymış? Geçen konuştuğumuz şehir fotoğrafları olabilir mi?");
        addExchange(conversation, "Eski mahallelerin gündelik yaşamını çekmişler. Siyah beyaz kareler de varmış.", "Çok ilgimi çeker. İnsanların günlük hayatını anlatan fotoğraflar hep daha samimi geliyor.");
        addExchange(conversation, "Sergi ücretsizmiş ve pazar gününe kadar açık. Bir saat ayırmak yeterli olabilir.", "Cumartesi öğleden sonra boşum. Önce sergiye gidip sonra kahve içebiliriz.");
        addExchange(conversation, "Bu hafta sonu programımız doluyor ama güzel şeylerle doluyor 🙂", "Aynen, iki plan da acele etmeden yapılabilir. Sergi girişindeki saatleri kontrol edelim.");
        addExchange(conversation, "Saatler on bir ile altı arasındaymış. Öğlen gibi gitsek kalabalık olmaz.", "Uyar. Girişte rehberli tur varsa katılırız, yoksa kendi tempomuzda gezeriz.");
        addExchange(conversation, "Fotoğraf çekmeye izin veriyorlar mı diye de bakacağım, bazı sergilerde yasak oluyor.", "Eserleri korumak için flaşsız izin verebilirler. Kuralları girişte sorarız.");
        addExchange(conversation, "Sergiden sonra en beğendiğimiz kareleri konuşmak güzel olur.", "Kesinlikle. Belki farklı ayrıntılar fark ederiz, bakış açımızı karşılaştırırız.");
        addExchange(conversation, "Cumartesi planını netleştirdik o zaman. Ben bilet gerekip gerekmediğini kontrol ederim.", "Harika, haberini bekliyorum. Güzel bir hafta sonu olacak!");

        addExchange(conversation, "Bu sohbet sayesinde hafta sonu için birkaç güzel plan çıktı.", "Evet, hem yürüyüş hem sergi hem de yemek fikri birikti, hepsini zamana yayarız.");
        addExchange(conversation, "Önce cumartesi sergiye gidelim, diğer planı hava durumuna göre seçeriz.", "Bence de. Hava açıksa sahilde yürürüz, yağmur varsa kitapçıları gezeriz.");
        addExchange(conversation, "İki seçenek de güzel. Ben akşam hava durumuna bakıp sana yazarım.", "Tamamdır. Ben de serginin ulaşım bilgisini ve kapanış saatini kontrol ederim.");
        addExchange(conversation, "Bu arada tarifin ölçülerini denedim, notlarını kaydettim. Güzel bir akşam yemeği olacak.", "Harika, tarif defterine ekle. Bir dahaki sefere beraber yaparız.");
        addExchange(conversation, "Memnuniyetle. Yemek yaparken müzik listesini de açarız, mutfak daha eğlenceli olur.", "Anlaştık, ben de sevdiğim birkaç şarkıyı eklerim.");
        addExchange(conversation, "Bu hafta kendime ayırdığım küçük şeyler iyi geldi, daha az telaşlı hissediyorum.", "Bazen planların arasında dinlenmeye de yer bırakmak gerekiyor.");
        addExchange(conversation, "Kesinlikle. Her şeyi aynı haftaya sıkıştırmayacağım, bazı planları sonraya bırakabiliriz.", "Güzel karar. Önemli olan her şeyi yetiştirmek değil, keyif alarak yapmak.");
        addExchange(conversation, "Öyle yapalım. Ben şimdi biraz kitap okuyup telefonu kenara bırakacağım.", "İyi dinlenmeler Ayşe. Sonra konuşuruz, güzel bir akşam olsun!");
    }

    private void addExchange(List<SeedLine> conversation, String fromAyse, String fromMehmet) {
        conversation.add(new SeedLine(true, fromAyse));
        conversation.add(new SeedLine(false, fromMehmet));
    }

    private boolean matchesSeedPrefix(
            List<ChatMessage> existingMessages,
            List<SeedLine> expectedMessages,
            AppUser ayse,
            AppUser mehmet) {
        for (int index = 0; index < existingMessages.size(); index++) {
            ChatMessage existing = existingMessages.get(index);
            SeedLine expected = expectedMessages.get(index);
            String expectedSender = expected.fromAyse() ? ayse.getUsername() : mehmet.getUsername();
            if (!existing.getContent().equals(expected.content())
                    || !existing.getSender().getUsername().equals(expectedSender)) {
                return false;
            }
        }
        return true;
    }

    private AppUser seedUser(
            UserRepository users,
            PasswordEncoder passwordEncoder,
            String username,
            String displayName) {
        return users.findByUsername(username).orElseGet(() -> {
            AppUser user = new AppUser(username, passwordEncoder.encode("pass"));
            user.setDisplayName(displayName);
            user.setCompanyName("Mimo Demo");
            return users.save(user);
        });
    }

    private record SeedLine(boolean fromAyse, String content) {
    }

    private record GroupSeedLine(AppUser sender, String content) {
    }
}
