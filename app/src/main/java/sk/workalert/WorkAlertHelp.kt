package sk.workalert

import android.content.Context

/** Complete in-app guide shown in the currently selected language. */
object WorkAlertHelp {
    fun text(context: Context): String = WorkAlertLanguage.text(context, SLOVAK, RUSSIAN)

    private val SLOVAK = """
WORKALERT 2.1 — POUŽÍVATEĽSKÁ PRÍRUČKA

1. Na čo slúži WorkAlert
WorkAlert umožňuje rýchlo upozorniť kolegov v skupine. Člen môže odoslať signál, ostatní môžu odpovedať ÁNO alebo NIE. Aplikácia môže zostať zatvorená; skupinové oznámenia a doručovanie upozornení fungujú na pozadí, ak má telefón internet a povolené oznámenia.

2. Jazyk a pomocník
Vľavo hore stlačte „SK / RU“ a prepnete medzi slovenčinou a ruštinou. Voľba sa uloží v telefóne. Tlačidlo „?“ vpravo hore otvorí túto príručku v zvolenom jazyku. Príručka sa dá posúvať.

3. Vytvorenie skupiny a pozvanie kolegov
1) Stlačte „VYTVORIŤ SKUPINU“ a zadajte názov (1 až 40 znakov).
2) Po vytvorení sa zobrazí štvormiestny pripájací kód. Pošlite ho kolegovi.
3) Kód môžete neskôr zobraziť znova: otvorte „SPRÁVA SKUPINY“ a vyberte „Zobraziť pripájací kód“.
4) Ak chcete zneplatniť starý kód, zvoľte „Zmeniť kód pozvánky“. Zobrazí sa nový kód a starý prestane fungovať. Členovia, ktorí už sú v skupine, zostanú pripojení.

4. Pripojenie ku skupine
Stlačte „VSTÚPIŤ POMOCOU KÓDU“, zadajte všetky štyri číslice a potvrďte. Skontrolujte, či vám správca poslal aktuálny kód.

5. Ovládanie signálu v skupine
Každá skupina má tri tlačidlá:
• „NIE“ vľavo — odpoveď na aktuálny signál.
• Názov skupiny uprostred — odošle nový signál všetkým členom.
• „ÁNO“ vpravo — odpoveď na aktuálny signál.

Keď signál nie je aktívny, stredné tlačidlo je červené a odpovede ÁNO/NIE sú sivé. Po novom signáli sa stredné tlačidlo zmení na žlté a obe odpovede zostanú sivé, kým niekto neodpovie. Odpoveď ÁNO sa rozsvieti nazeleno, odpoveď NIE načerveno; stredné tlačidlo zostáva žlté.

Odpoveď môže zmeniť ktorýkoľvek člen. Opätovným stlačením práve aktívnej odpovede ju člen potvrdí/zruší: odpoveď sa vynuluje, bočné tlačidlá zošednú a stredné tlačidlo sa vráti na červenú. Ďalší nový signál začne nový cyklus odpovedí.

6. Oznámenia a ich zatváranie
Každá skupina má vlastné trvalé oznámenie. Oznámenie zostáva aj po zatvorení aplikácie. Obsahuje rovnaké tri tlačidlá ako karta skupiny; môžete poslať signál alebo odpovedať priamo z oznámenia.

Tlačidlo „×“ na karte jednotlivej skupiny skryje oznámenie iba tejto skupiny na tomto telefóne. Neodpojí vás zo skupiny. Pri ďalšom novom signáli v skupine sa oznámenie znovu zobrazí.

Vysoké tlačidlo „×“ naľavo od zoznamu skupín skryje oznámenia všetkých vašich skupín naraz na tomto telefóne. Jeho výška sleduje celý zoznam: pri jednej skupine je nízke, pri viacerých je vyššie. Členstvo v skupinách zostane zachované. Keď príde nový signál, príslušné oznámenie sa znovu zobrazí. Toto je praktické napríklad po skončení zmeny.

7. Zvuk a vibrácie
Predvolený zvuk je dodaný zvuk WorkAlert 3841 Hz. V správe skupiny môže správca vybrať zvuk pre svoju skupinu; výber sa synchronizuje členom skupiny, keď je dostupné pripojenie a aktuálna serverová funkcia. K dispozícii je pôvodný zvuk WorkAlert, desať krátkych zvukov a desať nových signálov Morse 1 až 10. Signály Morse prehrávajú kód príslušnej číslice (desiaty variant prehrá 1 a 0). Pri týchto aj pri doterajších zvukoch vibrovanie sleduje rytmus tónov. Tlačidlo „TEST ZVUKU“ prehrá zvuk vybraný pre prvú skupinu, prípadne predvolený zvuk, aby ste si overili hlasitosť. Aplikácia prehráva zvuk na plnej úrovni; skutočnú hlasitosť ovplyvňuje nastavenie hlasitosti telefónu a zvukové smerovanie zariadenia.

Prichádzajúci signál od kolegu prehrá vybraný zvuk a vibráciu. Pri stlačení ÁNO alebo NIE sa telefón zavibruje; keď odpoveď dostanú ostatní členovia, ich telefón zavibruje bez prehrania zvuku. Zvuky oznámení riadi aplikácia; vibrácie musí povoľovať aj systém a samotný telefón musí mať vibračný motor.

8. Správa skupiny a odchod
Správca môže cez „SPRÁVA SKUPINY“ premenovať skupinu, zobraziť alebo zmeniť pripájací kód, vybrať zvuk signálu alebo skupinu odstrániť. Odstránenie skupiny odpojí všetkých jej členov a zneplatní kód.
Bežný člen môže stlačiť „OPUSTIŤ SKUPINU“. Tým sa odpojí a oznámenie tejto skupiny sa odstráni. Správca nemôže skupinu opustiť bez toho, aby ju odstránil alebo previedol správu.

9. Oznámenia a riešenie problémov
• Ak oznámenia nevidíte, povoľte WorkAlert oznámenia v nastaveniach Androidu. Na novších verziách Androidu povoľte aj systémovú žiadosť o oznámenia pri prvom spustení.
• Skontrolujte internetové pripojenie a to, či ste stále členom skupiny.
• Ak nepočuť zvuk, skontrolujte hlasitosť médií/telefonických upozornení, tichý režim a výstup Bluetooth. Skúste „TEST ZVUKU“.
• Ak odpoveď alebo nový signál nereaguje, počkajte chvíľu a skúste to znova; odoslanie signálov má krátky limit proti opakovanému klepaniu.
• Zmena skupinového zvuku sa uloží a rozpošle cez serverovú funkciu. Ak výber zlyhá alebo sa na ostatných telefónoch neprejaví, skontrolujte pripojenie a dostupnosť aktualizovanej serverovej časti.

10. Súkromie a bežné používanie
Pripájací kód zdieľajte len s kolegami, ktorých chcete pozvať. Správca ho môže zmeniť; tým zablokuje nové pripojenia cez starý kód. Zatvorenie oznámenia nikoho neodpojí. Ak sa chcete odpojiť, použite „OPUSTIŤ SKUPINU“ alebo správu skupiny.
    """.trimIndent()

    private val RUSSIAN = """
WORKALERT 2.1 — ПОЛНОЕ РУКОВОДСТВО

1. Для чего нужен WorkAlert
WorkAlert помогает быстро позвать коллег в группе. Участник отправляет сигнал, остальные отвечают «ДА» или «НЕТ». Приложение можно закрыть: групповые уведомления и доставка сигналов продолжают работать в фоне, если у телефона есть интернет и системе разрешены уведомления.

2. Язык и справка
Нажмите «SK / RU» вверху слева, чтобы переключить словацкий и русский языки. Выбор сохраняется на этом телефоне. Кнопка «?» вверху справа открывает это руководство на выбранном языке. Текст справки можно прокручивать.

3. Создание группы и приглашение коллег
1) Нажмите «СОЗДАТЬ ГРУППУ» и введите название длиной от 1 до 40 символов.
2) После создания появится четырёхзначный код подключения. Передайте его коллеге.
3) Код можно посмотреть позднее: откройте «УПРАВЛЕНИЕ ГРУППОЙ» и выберите «Показать код подключения».
4) Чтобы сделать старый код недействительным, выберите «Изменить код подключения». Появится новый код, старый перестанет работать. Участники, уже состоящие в группе, останутся в ней.

4. Вступление в группу
Нажмите «ВСТУПИТЬ ПО КОДУ», введите все четыре цифры и подтвердите. Если код не сработал, попросите администратора проверить, не менял ли он его.

5. Сигнал и ответы в группе
У каждой группы есть три кнопки:
• «НЕТ» слева — ответ на текущий сигнал.
• Название группы посередине — отправка нового сигнала всем участникам.
• «ДА» справа — ответ на текущий сигнал.

Когда активного сигнала нет, центральная кнопка красная, а «ДА» и «НЕТ» серые. После нового сигнала центральная кнопка становится жёлтой; боковые кнопки остаются серыми, пока кто-нибудь не ответит. Ответ «ДА» подсвечивается зелёным, «НЕТ» — красным. Центральная кнопка при этом остаётся жёлтой.

Ответ можно изменить любому участнику. Если повторно нажать на уже активную кнопку ответа, ответ сбросится: боковые кнопки станут серыми, а центральная — красной. Следующий новый сигнал начинает новый цикл ответов.

6. Уведомления и их закрытие
Для каждой группы создаётся отдельное постоянное уведомление. Оно остаётся в панели уведомлений даже после закрытия приложения. В нём есть те же три кнопки: можно отправить сигнал или ответить прямо из уведомления.

Кнопка «×» в карточке конкретной группы скрывает только её уведомление на этом телефоне. Она не выводит вас из группы. При следующем новом сигнале этой группы уведомление появится снова.

Высокая кнопка «×» слева от списка групп скрывает уведомления всех ваших групп сразу на этом телефоне. Её высота соответствует всему списку: при одной группе кнопка короткая, при нескольких — выше. Вы останетесь участником групп. При новом сигнале соответствующее уведомление появится снова. Это удобно, например, в конце смены.

7. Звуки и вибрация
По умолчанию используется звук WorkAlert 3841 Гц. Администратор может выбрать звук для своей группы; выбор синхронизируется с участниками, когда есть подключение и доступна актуальная серверная функция. В приложении есть исходный звук WorkAlert, десять коротких сигналов и десять вариантов Морзе с номерами от 1 до 10. Вариант 10 воспроизводит код цифр 1 и 0. Для них и для прежних звуков вибрация повторяет ритм звуковых импульсов. Кнопка «ТЕСТ ЗВУКА» проигрывает звук первой группы, а если групп нет — звук по умолчанию, чтобы проверить громкость. Приложение передаёт звук на максимальном уровне; фактическая громкость зависит от настроек телефона и выбранного аудиовыхода.

Полученный от коллеги сигнал сопровождается выбранным звуком и вибрацией. При нажатии «ДА» или «НЕТ» телефон вибрирует; при получении ответа остальные участники получают только вибрацию без звука. Вибрация также зависит от системных настроек и наличия вибромотора в телефоне.

8. Управление группой и выход
Администратор через «УПРАВЛЕНИЕ ГРУППОЙ» может переименовать группу, посмотреть или сменить код подключения, выбрать звук сигнала и удалить группу. Удаление группы отключает всех участников и делает код недействительным.
Обычный участник может нажать «ПОКИНУТЬ ГРУППУ». Он будет отключён, а уведомление этой группы удалится. Администратор не может выйти из группы, не удалив её или не передав управление.

9. Уведомления и устранение проблем
• Если уведомления не появляются, разрешите уведомления WorkAlert в настройках Android. На новых версиях Android также подтвердите системный запрос при первом запуске.
• Проверьте интернет и убедитесь, что вы всё ещё состоите в группе.
• Если нет звука, проверьте громкость, беззвучный режим и подключённые Bluetooth-устройства. Нажмите «ТЕСТ ЗВУКА».
• Если ответ или новый сигнал не отправился, подождите немного и повторите действие. Между отправками сигнала действует короткая защита от частых нажатий.
• Выбор звука группы сохраняется и рассылается через серверную функцию. Если сохранить звук не удаётся или он не обновился на телефонах участников, проверьте подключение и доступность актуальной серверной части.

10. Безопасное использование
Передавайте код подключения только коллегам, которых хотите пригласить. Администратор может сменить код, чтобы запретить новые вступления по старому. Закрытие уведомления не отключает участника. Чтобы выйти из группы, используйте «ПОКИНУТЬ ГРУППУ» или управление группой.
    """.trimIndent()
}


