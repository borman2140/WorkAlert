package sk.workalert

import android.content.Context

/** Complete in-app guide shown in the currently selected language. */
object WorkAlertHelp {
    fun text(context: Context): String = WorkAlertLanguage.text(context, SLOVAK, RUSSIAN, ENGLISH)

    private val SLOVAK = """
WORKALERT 1.0 — POUŽÍVATEĽSKÁ PRÍRUČKA

1. Na čo slúži WorkAlert
WorkAlert umožňuje rýchlo upozorniť kolegov v skupine. Ktokoľvek zo skupiny môže odoslať signál a členovia môžu odpovedať ÁNO alebo NIE. Signály a odpovede sa doručujú cez internet. Oznámenia môžu fungovať aj po zatvorení aplikácie, ak má telefón internet a povolené oznámenia.

2. Jazyk a pomocník
Tlačidlo SK / RU / EN vľavo hore prepína slovenčinu, ruštinu a angličtinu. Voľba sa uloží v tomto telefóne. Tlačidlo ? vpravo hore otvorí túto príručku v zvolenom jazyku; text môžete posúvať.

3. Vytvorenie skupiny a pozvanie kolegov
1) Stlačte VYTVORIŤ SKUPINU, vyberte KARTU SIGNÁLU alebo KARTU SPRÁVY a zadajte názov. Nová karta sa zaradí do práve otvoreného priečinka; na hlavnej obrazovke sa vytvorí v hlavnom zozname.
2) Po vytvorení sa zobrazí štvormiestny pripájací kód. Pošlite ho kolegom, ktorých chcete pozvať.
3) Kód nájdete aj neskôr: správca otvorí SPRÁVU SKUPINY v spodnej časti karty; kód sa zobrazí vpravo hore v ponuke.
4) V ponuke môžete zmeniť pozývací kód. Starý kód potom prestane fungovať, existujúci členovia však zostanú pripojení.

4. Pripojenie ku skupine
Stlačte VSTÚPIŤ POMOCOU KÓDU, zadajte všetky štyri číslice a potvrďte. Nová skupina sa zaradí do priečinka, ktorý práve prezeráte. Ak kód nefunguje, požiadajte správcu o aktuálny kód.

5. Signál a odpovede
Pri vytváraní skupiny si vyberiete typ karty. KARTA SIGNÁLU funguje ako doteraz. Na KARTE SPRÁVY stlačením stredného tlačidla otvoríte krátky textový editor (najviac 100 znakov) a odošlete správu. U všetkých členov sa text zobrazí na žltom strednom tlačidle; prehrá sa nastavený zvuk a vibrácia. „NIE“ a „ÁNO“ odpovedajú na správu rovnako ako na bežný signál. Opätovným stlačením stredného tlačidla v neaktívnom stave pripravíte ďalšiu správu. Každú správu dostanú všetci členovia skupiny. V rozbalenom oznámení môžete klepnúť na žlté stredné tlačidlo a otvoriť malé okno na napísanie správy bez zobrazenia hlavnej obrazovky aplikácie. Text odošlete tlačidlom ODOSLAŤ. Alternatívne použite systémovú akciu „Napísať“ a odpovedzte priamo v paneli oznámení. Nad správou sa zobrazuje názov skupiny. Dlhší text sa zalomí až na tri riadky a písmo sa automaticky zmenší, aby sa celé zmestil na tlačidlo. Pri odoslaní vlastného textu telefón iba zavibruje; príjemca počuje zvuk a cíti vibráciu.
Keď nie je aktívny signál, stredné tlačidlo je červené a odpovede sú sivé. Po novom signáli stredné tlačidlo zožltne; ÁNO a NIE zostávajú sivé až do odpovede. ÁNO sa rozsvieti nazeleno a NIE načerveno. Stredné tlačidlo zostáva žlté. Rýchlym dvojitým stlačením aktívneho stredného tlačidla karty signálu — v aplikácii alebo v upozornení — signál zrušíte. Po prvom stlačení počkajte krátky okamih: jedno stlačenie signál odošle znova, druhé v tomto intervale ho zruší. Pri karte správy sa dvojité stlačenie na zrušenie nepoužíva.
Každý člen môže odpoveď zmeniť. Opätovným stlačením aktívnej odpovede ju vynuluje: odpovede zosivejú a stredné tlačidlo sa vráti na červenú. Tým člen potvrdí, že predchádzajúcu odpoveď zaznamenal.

6. Zapnutie a vypnutie oznámení skupín
Každá skupina má samostatné trvalé oznámenie. Oznámenie obsahuje tlačidlá NIE, názov skupiny alebo poslednú správu na strednom tlačidle a ÁNO; môže zostať zobrazené aj po zatvorení aplikácie.
Na karte skupiny je × vľavo hore a + vpravo hore. Keď sú oznámenia skupiny zapnuté, + je jemne zeleno zvýraznený. Stlačením × vypnete oznámenie aj budúce upozornenia, zvuk a vibrácie tejto skupiny iba na tomto telefóne. × sa zvýrazní načerveno. Stlačením + upozornenia skupiny znovu zapnete; zobrazí sa aj jej aktuálny stav. Vzhľad tlačidiel ukazuje, či je skupina zapnutá. Členstvo v skupine sa tým nemení. Karta priečinka má tiež × a +: ovládajú oznámenia všetkých skupín v priečinku aj v jeho podpriečinkoch. Tlačidlo × sa zvýrazní, keď sú všetky tieto skupiny vypnuté; + sa zvýrazní, keď sú všetky zapnuté. Pri zmiešanom stave nie je zvýraznené ani jedno.
Vysoké bočné tlačidlá × a + ovládajú oznámenia podľa otvoreného miesta. Zobrazia sa, keď sú na obrazovke aspoň dve karty; pri jednej skupine alebo priečinku zostane ich miesto prázdne, aby sa šírka karty nemenila. Na hlavnej obrazovke sa týkajú všetkých skupín vrátane priečinkov; vo vnútri priečinka len skupín v ňom a jeho podpriečinkoch. Zvýraznenie ukazuje stav tejto oblasti: × svieti, keď sú všetky skupiny vypnuté, + keď sú všetky zapnuté; pri zmiešanom stave nesvieti ani jedno. Nastavenia platia len pre tento telefón.
Tlačidlo ZAVRIEŤ VŠETKY UPOZORNENIA A UKONČIŤ uloží aktuálny výber zapnutých skupín, vypne všetky oznámenia, obnoví pôvodnú hlasitosť budíka a zatvorí aplikáciu. Tlačidlom OBNOVIŤ PREDCHÁDZAJÚCI VÝBER neskôr vrátite uložený stav skupín. Členstvo v skupinách zostane zachované.

7. Zvuk a vibrácie
Správca môže v ponuke SPRÁVA SKUPINY vybrať zvuk signálu pre svoju skupinu. Predvolený zvuk sa volá WorkAlert. Dostupné zvuky sú zabudované v aplikácii a výber sa zdieľa s členmi cez server, keď je spojenie dostupné. Pri prijatí signálu sa prehrá vybraný zvuk a vibrácia. Pri odpovedi sa telefón zavibruje; prijatie odpovede vyvolá vibráciu bez zvuku. Fungovanie vibrácií ovplyvňujú aj nastavenia Androidu.

8. Správa skupiny a odchod
Všetky karty majú dole tlačidlo SPRÁVA SKUPINY. Správca môže skupinu premenovať, zmeniť kód, vybrať zvuk alebo ju odstrániť. Správca aj člen môžu skupinu presunúť do iného priečinka. Člen môže v tomto menu aj opustiť skupinu. Presun mení len vaše miestne usporiadanie; opustenie skupiny odpojí vás od nej.
V ponuke presunu sa priečinky zobrazujú ako strom: ťuknutím vyberiete priečinok a rozbalíte jeho podpriečinky. Vybraný priečinok je zvýraznený; vytvorenie priečinka ho vytvorí v aktuálne vybranom umiestnení. Karta priečinka obsahuje SPRÁVA PRIEČINKA: premenovanie, presunutie s celým stromom alebo odstránenie. Ak priečinok nie je prázdny, môžete obsah odstrániť alebo presunúť do iného priečinka; výber cieľa vynechá odstraňovaný priečinok aj jeho podpriečinky. Skupiny, ktorých ste správcom, sa odstránia pre všetkých členov; zo skupín iných správcov odídete.

9. Riešenie problémov
• Ak sa oznámenia nezobrazujú, najprv skontrolujte zvýraznenie + na karte a potom povoľte oznámenia WorkAlert v nastaveniach Androidu.
• Skontrolujte internetové pripojenie a členstvo v skupine.
• Ak zvuk alebo vibrácia nefungujú, skontrolujte hlasitosť, režim Nerušiť, zvukový výstup a systémové nastavenia vibrácií.
• Ak sa signál alebo odpoveď neaktualizuje, počkajte chvíľu a skúste to znova.
• Zmena zvuku sa synchronizuje cez serverovú funkciu. Ak sa neprejaví u členov, skontrolujte pripojenie a dostupnosť serverovej časti.

10. Bezpečné používanie
Pripájací kód zdieľajte len s pozvanými kolegami. Správca môže kód zmeniť, čím zablokuje nové pripojenia cez starý kód. Vypnutie oznámenia nemení členstvo v skupine. Ak chcete odísť, použite OPUSTIŤ SKUPINU v správe skupiny.

11. Priečinky a navigácia
Tlačidlo VYTVORIŤ PRIEČINOK vytvorí priečinok v aktuálnom mieste. Priečinky môžu obsahovať skupiny aj ďalšie priečinky. Karty priečinkov sa otvárajú ťuknutím; cesta nad kartami vždy začína koreňom, napríklad „Hlavné / Práca / Zmena A“. Ťuknutím na časť cesty sa vrátite na danú úroveň. Tlačidlo Späť na telefóne tiež prejde o úroveň vyššie.
V menu SPRÁVA SKUPINY vyberte PRESUNÚŤ. Otvorí sa výber priečinka, ktorý zobrazuje iba podpriečinky aktuálnej úrovne. Cestu môžete použiť na návrat vyššie; tlačidlom PRESUNÚŤ SEM vyberiete otvorený priečinok a na hlavnej úrovni PRESUNÚŤ NA HLAVNÚ OBRAZOVKU. Tlačidlo VYTVORIŤ PRIEČINOK TU vytvorí priečinok v otvorenom mieste a presunie doň skupinu. Vytvorenie alebo vstup do skupiny ju uloží do práve otvoreného priečinka. Priečinky a ich obsah sú uložené iba v tomto telefóne; nemenia skupinu ani jej členov.
    """.trimIndent()

    private val RUSSIAN = """
WORKALERT 1.0 — ПОЛНОЕ РУКОВОДСТВО

1. Для чего нужен WorkAlert
WorkAlert помогает быстро позвать коллег в группу. Любой участник может отправить сигнал, а остальные — ответить «ДА» или «НЕТ». Сигналы и ответы доставляются через интернет. Уведомления могут работать и после закрытия приложения, если есть интернет и Android разрешает уведомления.

2. Язык и справка
Кнопка SK / RU / EN вверху слева переключает словацкий, русский и английский языки. Выбор сохраняется на этом телефоне. Кнопка ? вверху справа открывает это руководство на выбранном языке; текст можно прокручивать.

3. Создание группы и приглашение коллег
1) Нажмите СОЗДАТЬ ГРУППУ, выберите КАРТОЧКУ СИГНАЛА или КАРТОЧКУ СООБЩЕНИЯ и введите название. Новая карточка появится в открытой папке или в корне, если открыт главный экран.
2) После создания появится четырёхзначный код подключения. Передайте его коллегам, которых хотите пригласить.
3) Код можно посмотреть позже: администратор открывает УПРАВЛЕНИЕ ГРУППОЙ внизу карточки; код отображается справа вверху меню.
4) В меню можно изменить код приглашения. Старый код перестанет работать, а уже вступившие участники останутся в группе.

4. Вступление в группу
Нажмите ВСТУПИТЬ ПО КОДУ, введите все четыре цифры и подтвердите. Новая группа попадёт в папку, открытую в этот момент. Если код не подошёл, попросите администратора прислать актуальный.

5. Сигнал и ответы
При создании группы выберите тип карточки. КАРТОЧКА СИГНАЛА работает как обычно. На КАРТОЧКЕ СООБЩЕНИЯ нажатие центральной кнопки открывает поле ввода короткого текста (до 100 символов). После отправки текст появляется на жёлтой центральной кнопке у всех участников, одновременно звучат выбранный сигнал и вибрация. «НЕТ» и «ДА» отвечают на сообщение так же, как на обычный сигнал. Следующее нажатие центральной кнопки в неактивном состоянии позволяет отправить новое сообщение. Сообщение получают все участники группы. В развернутом уведомлении нажмите жёлтую центральную кнопку, чтобы открыть небольшое окно ввода сообщения без главного экрана приложения. Отправьте текст кнопкой «ОТПРАВИТЬ». Также можно воспользоваться системным действием «Написать» и ответить прямо в шторке. Над сообщением отображается название группы. Длинное сообщение переносится до трёх строк, а размер шрифта автоматически уменьшается, чтобы текст целиком поместился на кнопке. При отправке со своего телефона будет только виброотклик; получатель услышит сигнал и почувствует вибрацию.
Когда сигнала нет, центральная кнопка красная, а ответы серые. После нового сигнала центр становится жёлтым; «ДА» и «НЕТ» остаются серыми до ответа. «ДА» подсвечивается зелёным, «НЕТ» — красным. Центральная кнопка остаётся жёлтой. Быстро дважды нажмите на активную центральную кнопку карточки сигнала — в приложении или в уведомлении — чтобы сбросить сигнал. После первого нажатия подождите короткий момент: одиночное нажатие отправит сигнал повторно, второе в этом окне сбросит его. Для карточек сообщений сброс двойным нажатием не применяется.
Любой участник может изменить ответ. Повторное нажатие на уже активный ответ сбрасывает его: ответы становятся серыми, центральная кнопка возвращается к красному. Так участник подтверждает, что увидел предыдущий ответ.

6. Включение и отключение уведомлений групп
У каждой группы своё постоянное уведомление с кнопками «НЕТ», названием группы и «ДА». Оно может оставаться в панели уведомлений после закрытия приложения.
На карточке группы есть × слева вверху и + справа вверху. Когда уведомления группы включены, «+» слегка подсвечен зелёным. Нажатие «×» отключает уведомление и будущие сигналы, звук и вибрацию этой группы только на этом телефоне; «×» подсвечивается красным. Нажатие «+» снова включает уведомления и показывает актуальное состояние группы. Подсветка показывает, включены ли уведомления. Членство в группе не меняется. У папки тоже есть × и +: они отключают или включают уведомления всех групп в этой папке и её вложенных папках. Крестик подсвечивается, когда выключены все эти группы, плюс — когда включены все; при смешанном состоянии не подсвечивается ни одна кнопка.
Высокие боковые кнопки × и + управляют уведомлениями в зависимости от открытого места. Они видны, когда на экране есть хотя бы две карточки; если отображается одна группа или папка, их место остаётся пустым, чтобы ширина карточки не менялась. На главном экране они действуют на все группы, в том числе в папках; внутри папки — только на группы в ней и во вложенных папках. Подсветка показывает состояние этой области: × горит, когда отключены все группы, + — когда включены все; при смешанном состоянии не горит ни одна. Настройки действуют только на этом телефоне.
Кнопка ЗАКРЫТЬ ВСЕ УВЕДОМЛЕНИЯ И ВЫЙТИ сохраняет текущий набор включённых групп, отключает все уведомления, возвращает исходную громкость будильника и закрывает приложение. Кнопка ВОССТАНОВИТЬ ПРЕДЫДУЩИЙ НАБОР позже возвращает сохранённое состояние групп. Членство в группах сохраняется.

7. Звук и вибрация
Администратор выбирает звук сигнала для своей группы через УПРАВЛЕНИЕ ГРУППОЙ. Предустановленный звук называется WorkAlert. Звуки встроены в приложение, а выбор передаётся участникам через сервер при наличии связи. При получении сигнала проигрывается выбранный звук и вибрация. При отправке ответа телефон вибрирует; полученный ответ вызывает вибрацию без звука. На вибрацию также влияют настройки Android.

8. Управление группой и выход
На каждой карточке внизу есть кнопка УПРАВЛЕНИЕ ГРУППОЙ. Администратор может переименовать группу, сменить код, выбрать звук или удалить её. Администратор и участник могут переместить группу в папку. Участник также может покинуть группу из этого меню. Перемещение меняет только порядок на вашем телефоне; выход отключает вас от группы.
В окне перемещения папки показаны в виде дерева: нажмите на папку, чтобы выбрать её и раскрыть вложенные папки. Выбранная папка подсвечивается; новая папка создаётся внутри выбранного расположения. На карточке папки есть УПРАВЛЕНИЕ ПАПКОЙ: переименование, перемещение вместе со всем деревом и удаление. Если папка не пустая, можно удалить содержимое или перенести его в другую папку; в выборе места не будет удаляемой папки и её вложенных папок. При удалении группы, где вы администратор, удалятся для всех участников; из групп других администраторов вы выйдете.

9. Если что-то не работает
• Если уведомления не появляются, проверьте, подсвечена ли «+» на карточке, затем разрешите уведомления WorkAlert в настройках Android.
• Проверьте интернет и членство в группе.
• Если нет звука или вибрации, проверьте громкость, режим «Не беспокоить», аудиовыход и системные настройки вибрации.
• Если сигнал или ответ не обновился, подождите немного и повторите действие.
• Выбор звука передаётся серверной функцией. Если он не появился у участников, проверьте подключение и доступность серверной части.

10. Безопасное использование
Передавайте код подключения только приглашённым коллегам. Администратор может сменить код, чтобы запретить новые подключения по старому. Отключение уведомлений не меняет членство. Чтобы выйти, выберите ПОКИНУТЬ ГРУППУ в меню управления.

11. Папки и навигация
Кнопка СОЗДАТЬ ПАПКУ создаёт папку в текущем месте. Папки могут содержать группы и другие папки. Нажмите карточку папки, чтобы открыть её. Строка над карточками всегда показывает путь от корня, например «Главное / Работа / Смена А»; нажмите часть пути, чтобы вернуться на этот уровень. Кнопка «Назад» на телефоне также поднимает на один уровень.
В меню УПРАВЛЕНИЕ ГРУППОЙ выберите ПЕРЕМЕСТИТЬ. Откроется выбор папки с путём сверху и только вложенными папками текущего уровня. Нажмите папку, чтобы войти в неё, затем выберите ПЕРЕМЕСТИТЬ СЮДА; в корне можно переместить группу на главный экран. Кнопка СОЗДАТЬ ПАПКУ ЗДЕСЬ создаёт папку в текущем месте и помещает туда группу. Создание группы и вступление по коду помещают её в открытую папку. Папки и расположение групп хранятся только на этом телефоне и не меняют данные группы или расположение у коллег.
    """.trimIndent()

    private val ENGLISH = """
WORKALERT 1.0 — USER GUIDE

1. What WorkAlert does
WorkAlert lets colleagues quickly alert one another in a group. Any member can send a signal, and others can answer YES or NO. Signals and responses are delivered over the internet. Notifications can continue after the app is closed when internet access and Android notification permission are available.

2. Language and help
The SK / RU / EN button at the upper left switches between Slovak, Russian and English. The choice is saved on this phone. The ? button at the upper right opens this guide in the selected language; the guide can be scrolled.

3. Create a group and invite colleagues
1) Tap CREATE GROUP, choose SIGNAL CARD or MESSAGE CARD, then enter a name. The new card is placed in the open folder or at the root when you are on the home screen.
2) A four-digit joining code appears after creation. Share it with the colleagues you want to invite.
3) To see it later, the administrator taps GROUP MANAGEMENT at the bottom of the card. The code appears at the upper right of the menu.
4) The menu can generate a new invitation code. The old code stops working, while existing members remain in the group.

4. Join a group
Tap JOIN WITH CODE, enter all four digits and confirm. The joined group is placed in the folder currently open. If the code fails, ask the administrator for the current code.

5. Signals and responses
Choose a card type when creating a group. SIGNAL CARD works as usual. On a MESSAGE CARD, tapping the center opens a short text editor (up to 100 characters). After sending, every member sees the message on the yellow center button, and the selected tone and vibration play. NO and YES answer the message just like a regular signal. Tap the center again while idle to compose another message. Every group member receives the message. In the expanded notification, tap the yellow center button to open a small message composer without showing the app’s main screen. Send with the SEND button. You can also use the system “Write” action to reply directly in the notification shade. The group name appears above the message. Long messages wrap to up to three lines, and the font shrinks automatically so the entire text fits on the button. Sending a message from your phone vibrates only; recipients hear the tone and feel the vibration.
When no signal is active, the center is red and both answers are gray. After a new signal, the center turns yellow; YES and NO remain gray until someone responds. YES lights green and NO lights red. The center remains yellow. Quickly tap the active center button on a signal card twice—in the app or notification—to reset the signal. After the first tap, allow a brief moment: a single tap resends the signal; a second tap in that window resets it. Double-tap reset does not apply to message cards.
Any member can change a response. Tapping the active answer again clears it: both answers turn gray and the center returns to red. This lets a member acknowledge that they saw the previous response.

6. Enabling and disabling group notifications
Each group has its own persistent notification with NO, the group name or latest message on the center button, and YES controls. It can remain in the notification shade after the app is closed.
Each group card has × at the upper left and + at the upper right. When the group’s notifications are enabled, + has a subtle green highlight. Tapping × disables that group’s notification and future alerts, sound and vibration on this phone; × receives a subtle red highlight. Tapping + enables notifications again and shows the group’s current state. The highlights indicate whether notifications are enabled. Your group membership is unchanged. Folder cards also have × and + controls for all groups inside that folder, including nested folders. × is highlighted when every contained group is disabled; + is highlighted when every contained group is enabled. Neither is highlighted when the state is mixed.
The tall side × and + buttons apply to the currently open area. They appear when at least two cards are shown; when there is only one group or folder, their space stays empty so the card width does not change. On the home screen they affect all groups, including those in folders; inside a folder they affect only groups in that folder and its subfolders. Their highlight reflects that area: × lights when every group is off, + when every group is on, and neither lights for a mixed state. These settings apply only to this phone.
CLOSE ALL NOTIFICATIONS & EXIT saves which groups are enabled, disables all notifications, restores the original alarm volume and closes the app. RESTORE PREVIOUS SELECTION later restores the saved group states. Your group membership remains unchanged.

7. Sound and vibration
An administrator chooses the group signal sound from GROUP MANAGEMENT. The default sound is named WorkAlert. Sounds are built into the app, and the choice is shared with members through the server when connected. Receiving a signal plays the selected sound and vibration. Sending a response vibrates the phone; receiving a response vibrates without sound. Android vibration settings also apply.

8. Group management and leaving
Every card has GROUP MANAGEMENT at the bottom. Administrators can rename or delete a group, change its joining code, or choose its signal sound. Both administrators and members can move the group to a folder. A member can also leave the group from this menu. Moving changes only the local organization; leaving disconnects you from the group.
The move dialog shows folders as a tree: tap a folder to select it and expand its subfolders. The selected folder is highlighted, and a new folder is created inside the selected location. Folder cards have FOLDER MANAGEMENT for renaming, moving the folder with its full tree, or deleting it. When a folder has contents, choose to delete them or move them to another folder; the destination picker excludes the folder being deleted and its subfolders. Deleting contents deletes groups you administer for all members; you leave groups administered by someone else.

9. Troubleshooting
• If notifications are missing, check whether + is highlighted on the card, then allow WorkAlert notifications in Android settings.
• Check internet access and group membership.
• If sound or vibration is missing, check volume, Do Not Disturb, audio routing and Android vibration settings.
• If a signal or response does not update, wait briefly and try again.
• Group sound choices are shared through a server function. If other members do not receive a change, check the connection and server availability.

10. Safe use
Share the joining code only with invited colleagues. An administrator can change the code to block new joins with the old one. Disabling notifications does not affect membership. To leave a group, choose LEAVE GROUP in group management.

11. Folders and navigation
CREATE FOLDER adds a folder at the current location. Folders can contain groups and subfolders. Tap a folder card to open it. The row above the cards always shows the path from the root, such as “Home / Work / Shift A”; tap a path segment to return to that level. The phone’s Back button also moves up one level.
In GROUP MANAGEMENT, choose MOVE. The folder picker shows the current path and only the subfolders at that level. Tap a folder to enter it, then choose MOVE HERE; at the root, choose MOVE TO MAIN SCREEN. CREATE FOLDER HERE creates a folder at the current level and places the group inside it. Creating or joining a group places it in the currently open folder. Folders and group locations are saved only on this phone; they do not change group data or what colleagues see.
    """.trimIndent()
}
