package sk.workalert

import android.content.Context

/** Complete in-app guide shown in the currently selected language. */
object WorkAlertHelp {
    fun text(context: Context): String = WorkAlertLanguage.text(context, SLOVAK, RUSSIAN, ENGLISH)

    private val SLOVAK = """
WORKALERT 1.0 — POUŽÍVATEĽSKÁ PRÍRUČKA

1. Na čo slúži WorkAlert
WorkAlert umožňuje rýchlo upozorniť kolegov v skupine. Člen môže odoslať signál, ostatní môžu odpovedať ÁNO alebo NIE. Aplikácia môže zostať zatvorená; skupinové oznámenia a doručovanie upozornení fungujú na pozadí, ak má telefón internet a povolené oznámenia.

2. Jazyk a pomocník
Vľavo hore stlačte „SK / RU / EN“ a prepnete medzi slovenčinou, ruštinou a angličtinou. Voľba sa uloží v telefóne. Tlačidlo „?“ vpravo hore otvorí túto príručku v zvolenom jazyku. Príručka sa dá posúvať.

3. Vytvorenie skupiny a pozvanie kolegov
1) Stlačte „VYTVORIŤ SKUPINU“ a zadajte názov (1 až 40 znakov).
2) Po vytvorení sa zobrazí štvormiestny pripájací kód. Pošlite ho kolegovi.
3) Kód sa zobrazuje vpravo hore po otvorení ponuky ⋮ v karte skupiny.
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
Predvolený zvuk je dodaný zvuk WorkAlert 3841 Hz. V správe skupiny môže správca vybrať zvuk pre svoju skupinu; výber sa synchronizuje členom skupiny, keď je dostupné pripojenie a aktuálna serverová funkcia. K dispozícii je pôvodný zvuk WorkAlert a desať krátkych zvukov. Tlačidlo „TEST ZVUKU“ prehrá predvolený zvuk, aby ste si overili hlasitosť. Aplikácia prehráva zvuk na plnej úrovni; skutočnú hlasitosť ovplyvňuje nastavenie hlasitosti telefónu a zvukové smerovanie zariadenia.

Prichádzajúci signál od kolegu prehrá vybraný zvuk a vibráciu. Pri stlačení ÁNO alebo NIE sa telefón zavibruje; keď odpoveď dostanú ostatní členovia, ich telefón zavibruje bez prehrania zvuku. Zvuky oznámení riadi aplikácia; vibrácie musí povoľovať aj systém a samotný telefón musí mať vibračný motor.

8. Správa skupiny a odchod
Správca môže cez ponuku ⋮ premenovať skupinu, zmeniť pripájací kód, vybrať zvuk signálu alebo skupinu odstrániť. Odstránenie skupiny odpojí všetkých jej členov a zneplatní kód.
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
WORKALERT 1.0 — ПОЛНОЕ РУКОВОДСТВО

1. Для чего нужен WorkAlert
WorkAlert помогает быстро позвать коллег в группе. Участник отправляет сигнал, остальные отвечают «ДА» или «НЕТ». Приложение можно закрыть: групповые уведомления и доставка сигналов продолжают работать в фоне, если у телефона есть интернет и системе разрешены уведомления.

2. Язык и справка
Нажмите «SK / RU / EN» вверху слева, чтобы переключать словацкий, русский и английский языки. Выбор сохраняется на этом телефоне. Кнопка «?» вверху справа открывает это руководство на выбранном языке. Текст справки можно прокручивать.

3. Создание группы и приглашение коллег
1) Нажмите «СОЗДАТЬ ГРУППУ» и введите название длиной от 1 до 40 символов.
2) После создания появится четырёхзначный код подключения. Передайте его коллеге.
3) Код отображается справа вверху меню ⋮ в карточке группы.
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
По умолчанию используется звук WorkAlert 3841 Гц. Администратор может выбрать звук для своей группы; выбор синхронизируется с участниками, когда есть подключение и доступна актуальная серверная функция. В приложении есть исходный звук WorkAlert и десять коротких сигналов. Кнопка «ТЕСТ ЗВУКА» проигрывает звук по умолчанию, чтобы проверить громкость. Приложение передаёт звук на максимальном уровне; фактическая громкость зависит от настроек телефона и выбранного аудиовыхода.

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

    private val ENGLISH = """
        WORKALERT 1.0 — USER GUIDE
        
        1. What WorkAlert does
        WorkAlert lets you quickly alert colleagues in a group. A member can send a signal, and other members can answer YES or NO. Group notifications can remain active when the app is closed, provided the phone has internet access and notifications are allowed.
        
        2. Language and help
        Tap SK / RU / EN at the upper left to cycle through Slovak, Russian and English. The choice is saved on this phone. Tap ? at the upper right to open this guide in the selected language. The guide can be scrolled.
        
        3. Create a group and invite colleagues
        1) Tap CREATE GROUP and enter a name from 1 to 40 characters.
        2) A four-digit connection code appears after the group is created. Share it with the colleagues you want to invite.
        3) To see the code later, tap ⋮ in the upper-right corner of the group card. The code appears at the upper-right of that menu.
        4) To invalidate the old code, choose Change invitation code. A new code is shown; the old one stops working. Current members stay in the group.
        
        4. Join a group
        Tap JOIN WITH CODE, enter all four digits and confirm. If the code does not work, ask the administrator to check whether it has changed.
        
        5. Signals and responses
        Each group card has three controls:
        • NO on the left answers the current signal.
        • The group name in the middle sends a new signal to all group members.
        • YES on the right answers the current signal.
        
        When no signal is active, the middle button is red and YES/NO are gray. When a new signal arrives, the middle button turns yellow; the side buttons remain gray until someone responds. YES lights green and NO lights red. The middle button stays yellow.
        
        Any member can change a response. Tapping the currently active answer again clears it: both side buttons turn gray and the middle button returns to red. The next signal starts a new response cycle.
        
        6. Group notifications
        Each group has its own persistent notification. It remains in the notification shade when the app is closed and provides the same signal, YES and NO controls as the group card.
        
        The × button on a group card hides only that group’s notification on this phone. It does not remove you from the group. The notification appears again when that group sends another signal.
        
        The tall × button to the left of the group list hides notifications for all your groups on this phone. Its height follows the list. You remain a member of every group, and a notification reappears when a new signal arrives.
        
        7. Sounds and vibration
        The default sound is the WorkAlert 3841 Hz tone. An administrator can choose a sound for their group; the choice is shared with members when the server connection is available. The list includes the original WorkAlert tone, ten short beeps and ten Morse-code digits. Use TEST SOUND to preview the currently selected sound. Playback uses full app volume, while the actual level also depends on the phone’s volume controls and audio routing.
        
        Incoming signals play the group’s selected sound and vibration. Tapping YES or NO gives a light haptic response; other members’ phones vibrate when an answer arrives without playing a sound. System vibration settings and the phone’s vibration motor also affect haptics.
        
        8. Group menu and leaving
        Administrators tap ⋮ in the top-right corner of a group card to rename or delete the group, change its invitation code, or choose the group signal sound. The connection code appears at the top-right of this menu.
        A regular member can tap LEAVE GROUP. Leaving disconnects the member and removes that group’s notification. An administrator must delete the group to end it for everyone.
        
        9. Notifications and troubleshooting
        • If notifications are missing, allow WorkAlert notifications in Android settings. On newer Android versions, also allow the notification request shown when the app starts.
        • Check the internet connection and confirm that you are still a group member.
        • If a sound cannot be heard, check media and notification volume, silent mode and Bluetooth audio routing. Try TEST SOUND.
        • If a signal or response does not update, wait briefly and try again. Signal sending has a short limit to prevent repeated taps.
        • Group sound changes are saved and shared through the server function. If a change fails to save or does not reach other phones, check the connection and that the server function is available.
        
        10. Privacy and everyday use
        Share a connection code only with colleagues you want to invite. An administrator can change the code to prevent new members from using the old one. Hiding a notification does not remove anyone from a group. To disconnect, use LEAVE GROUP or the administrator’s group controls.
    """.trimIndent()
}
