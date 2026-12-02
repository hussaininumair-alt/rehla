#!/usr/bin/env python3
"""Single source for Rehla's UI strings. Writes values/ and values-ar/ and fails if any key is missing.

Run from the repo root:  python3 tools/strings.py
"""
import re, glob, sys, pathlib
from xml.sax.saxutils import escape

S = {  # key: (English, Arabic)
 'app_name': ('Rehla', 'رحلة'),
 # Navigation
 'nav_home': ('Home', 'الرئيسية'), 'nav_explore': ('Explore', 'استكشاف'),
 'nav_library': ('Library', 'المكتبة'), 'nav_prayer': ('Prayer', 'الصلاة'),
 # Onboarding
 'welcome_tagline': ('Your Quran. Your journey.', 'قرآنك. رحلتك.'),
 'begin': ('Begin', 'ابدأ'), 'continue_label': ('Continue', 'متابعة'), 'skip': ('Skip', 'تخطٍّ'), 'not_now': ('Not now', 'ليس الآن'),
 'onboarding_language_title': ('Language', 'اللغة'),
 'onboarding_language_body': ('You can change this any time in Settings.', 'يمكنك تغييرها في أي وقت من الإعدادات.'),
 'onboarding_reciters_title': ('Choose your reciters', 'اختر قرّاءك'),
 'onboarding_reciters_body': ('We\'ll keep them close on your home screen.', 'سنضعهم في متناولك على الشاشة الرئيسية.'),
 'onboarding_reciters_offline': ('Reciters will appear once you\'re online. You can choose them later.', 'سيظهر القرّاء عند اتصالك بالإنترنت. يمكنك اختيارهم لاحقًا.'),
 'onboarding_location_title': ('Prayer times', 'مواقيت الصلاة'),
 'location_rationale': ('Allow Rehla to calculate accurate prayer times for your location.', 'اسمح لرحلة بحساب مواقيت الصلاة بدقة حسب موقعك.'),
 'location_optional_note': ('Listening works without location. Your location stays on this device.', 'الاستماع يعمل دون الموقع، ويبقى موقعك على هذا الجهاز فقط.'),
 'location_set_to': ('Location: %1$s', 'الموقع: %1$s'),
 'onboarding_method_title': ('Calculation method', 'طريقة الحساب'),
 'onboarding_method_body': ('Choose the method used where you live. We\'ve suggested one based on your region.', 'اختر الطريقة المعتمدة في بلدك. اقترحنا طريقة بحسب منطقتك.'),
 'ready_title': ('You\'re ready', 'كل شيء جاهز'),
 'ready_body': ('Find a Surah, choose a reciter, and listen.', 'اختر سورة وقارئًا، واستمع.'),
 'start_listening': ('Start listening', 'ابدأ الاستماع'),
 # Home
 'greeting_morning': ('Good morning', 'صباح الخير'), 'greeting_afternoon': ('Good afternoon', 'طاب يومك'), 'greeting_evening': ('Good evening', 'مساء الخير'),
 'home_prayer_in_minutes': ('%1$s in %2$d min', '%1$s بعد %2$d دقيقة'),
 'home_prayer_in_hours': ('%1$s in %2$dh %3$dm', '%1$s بعد %2$d س %3$d د'),
 'home_continue_listening': ('Continue listening', 'تابع الاستماع'),
 'home_recently_played': ('Recently played', 'استمعت مؤخرًا'),
 'home_your_reciters': ('Your reciters', 'قرّاؤك'),
 'home_discover': ('Discover recitations', 'اكتشف التلاوات'),
 'home_today': ('Today', 'اليوم'),
 'daily_kahf_title': ('Listen to Surah Al-Kahf', 'استمع إلى سورة الكهف'),
 'daily_kahf_body': ('It\'s Friday.', 'إنه يوم الجمعة.'),
 'daily_mulk_title': ('Listen to Surah Al-Mulk', 'استمع إلى سورة الملك'),
 'daily_mulk_body': ('Before you sleep.', 'قبل النوم.'),
 'daily_discover_title': ('Discover a new reciter', 'اكتشف قارئًا جديدًا'),
 'time_left': ('%1$s left', 'بقي %1$s'),
 'see_all': ('See all', 'عرض الكل'),
 # Collections
 'collection_featured': ('Featured reciters', 'قرّاء مختارون'),
 'collection_featured_desc': ('Well-loved reciters, contemporary and classical.', 'قرّاء محبوبون من المعاصرين والروّاد.'),
 'collection_classical': ('The great Egyptian school', 'روّاد التلاوة'),
 'collection_classical_desc': ('Recordings by the masters of the twentieth century and those who followed them.', 'تسجيلات لكبار القرّاء في القرن العشرين ومن تبعهم.'),
 'collection_haramain': ('Imams of the Two Holy Mosques', 'أئمة الحرمين الشريفين'),
 'collection_haramain_desc': ('Reciters who have led prayer at Al-Masjid al-Haram or Al-Masjid an-Nabawi.', 'قرّاء أمّوا المصلين في المسجد الحرام أو المسجد النبوي.'),
 'collection_mujawwad': ('Mujawwad recitations', 'التلاوات المجوّدة'),
 'collection_mujawwad_desc': ('Melodic, unhurried recitation with full tajweed.', 'تلاوة مرتّلة بتأنٍّ وتجويد كامل.'),
 'collection_muallim': ('Slow and measured', 'التلاوة التعليمية'),
 'collection_muallim_desc': ('Muʿallim recordings, recited slowly for learning and memorisation.', 'المصحف المعلّم، تلاوة بطيئة للتعلّم والحفظ.'),
 'collection_complete': ('Complete Quran', 'ختمات كاملة'),
 'collection_complete_desc': ('Reciters with all 114 Surahs in at least one recording.', 'قرّاء لديهم تسجيل كامل للسور الـ114.'),
 'collection_other_riwayat': ('Other readings', 'روايات أخرى'),
 'collection_other_riwayat_desc': ('Warsh, Qalun, al-Duri and other riwayat beyond Hafs.', 'ورش وقالون والدوري وغيرها من الروايات.'),
 'collection_short_surahs': ('Short Surahs', 'قصار السور'),
 'collection_short_surahs_desc': ('Juz\' ʿAmma: from An-Naba\' to An-Nas.', 'جزء عمّ: من النبأ إلى الناس.'),
 # Explore
 'search_hint': ('Find a Surah or reciter', 'ابحث عن سورة أو قارئ'),
 'tab_surahs': ('Surahs', 'السور'), 'tab_reciters': ('Reciters', 'القرّاء'),
 'filter_all_styles': ('All', 'الكل'), 'filter_riwayah': ('Riwayah', 'الرواية'), 'filter_all_riwayat': ('All riwayat', 'كل الروايات'),
 'sort_alphabetical': ('A–Z', 'أبجديًا'), 'sort_most_recordings': ('Most recordings', 'الأكثر تسجيلًا'),
 'style_murattal': ('Murattal', 'مرتّل'), 'style_mujawwad': ('Mujawwad', 'مجوّد'), 'style_muallim': ('Muʿallim', 'معلّم'), 'style_other': ('Other', 'أخرى'),
 'no_reciters_match': ('No reciters match these filters', 'لا يوجد قرّاء بهذه الخيارات'),
 'clear_filters': ('Clear filters', 'مسح التصفية'),
 'no_results_title': ('Nothing found', 'لا توجد نتائج'),
 'no_results_body': ('Nothing matches “%1$s”. Try the Arabic or English name.', 'لا شيء يطابق «%1$s». جرّب الاسم بالعربية أو الإنجليزية.'),
 'makki': ('Makki', 'مكية'), 'madani': ('Madani', 'مدنية'),
 'surah_number': ('Surah %1$d', 'السورة %1$d'),
 'choose_a_reciter': ('Choose a reciter', 'اختر قارئًا'),
 'filter_reciters_hint': ('Filter reciters', 'ابحث في القرّاء'),
 'catalog_unavailable_title': ('Reciters aren\'t available yet', 'القرّاء غير متاحين بعد'),
 'catalog_unavailable_body': ('Connect to the internet to load the reciter catalogue. Downloaded Surahs still play.', 'اتصل بالإنترنت لتحميل قائمة القرّاء. السور المحمّلة تعمل دون اتصال.'),
 'reciter_not_found': ('This reciter is no longer available', 'هذا القارئ لم يعد متاحًا'),
 # Reciter
 'action_play': ('Play', 'تشغيل'), 'action_play_all': ('Play all', 'تشغيل الكل'),
 'action_download_all': ('Download all', 'تحميل الكل'), 'downloaded': ('Downloaded', 'محمّل'),
 'recordings': ('Recordings', 'التسجيلات'),
 'n_downloaded': ('%1$d downloaded', '%1$d محمّلة'),
 'source_named': ('Source: %1$s', 'المصدر: %1$s'),
 'make_default_reciter': ('Use as my default', 'اجعله القارئ الافتراضي'),
 'default_reciter_set': ('Your default reciter', 'قارئك الافتراضي'),
 'download_all_title': ('Download all Surahs?', 'تحميل كل السور؟'),
 'download_all_body': ('%1$d Surahs by %2$s will be saved for offline listening.', 'سيتم حفظ %1$d سورة بصوت %2$s للاستماع دون اتصال.'),
 'download_all_wifi_note': ('Downloads will run when you\'re on Wi‑Fi.', 'سيتم التحميل عند الاتصال بشبكة Wi‑Fi.'),
 # Track actions
 'action_play_next': ('Play next', 'تشغيل التالي'), 'action_add_to_queue': ('Add to queue', 'إضافة إلى قائمة التشغيل'),
 'action_add_to_playlist': ('Add to playlist', 'إضافة إلى مجموعة'),
 'action_favourite': ('Add to favourites', 'إضافة إلى المفضلة'), 'action_unfavourite': ('Remove from favourites', 'إزالة من المفضلة'),
 'action_download': ('Download', 'تحميل'), 'action_remove_download': ('Remove download', 'حذف التحميل'),
 'action_cancel_download': ('Cancel download', 'إلغاء التحميل'), 'action_go_to_reciter': ('Go to reciter', 'الانتقال إلى القارئ'),
 'remove_from_playlist': ('Remove from playlist', 'إزالة من المجموعة'),
 # Player
 'now_playing': ('Now playing', 'يُتلى الآن'), 'queue': ('Queue', 'قائمة التشغيل'),
 'queue_hint': ('Press and hold the handle to reorder.', 'اضغط مطولًا على المقبض لإعادة الترتيب.'),
 'clear_upcoming': ('Clear upcoming', 'مسح القادم'),
 'playback_speed': ('Playback speed', 'سرعة التشغيل'), 'speed_normal': ('Normal', 'عادية'),
 'sleep_timer': ('Sleep timer', 'مؤقت الإيقاف'), 'sleep_minutes': ('%1$d minutes', '%1$d دقيقة'),
 'sleep_end_of_surah': ('End of this Surah', 'نهاية هذه السورة'), 'sleep_off': ('Turn off timer', 'إيقاف المؤقت'),
 'sleep_until': ('Pausing at %1$s', 'سيتوقف عند %1$s'),
 'repeat': ('Repeat', 'التكرار'), 'repeat_off': ('Off', 'بدون تكرار'), 'repeat_all': ('Repeat all', 'تكرار الكل'), 'repeat_one': ('Repeat this Surah', 'تكرار السورة'),
 # Library
 'downloads_title': ('Downloads', 'التحميلات'), 'n_in_progress': ('%1$d in progress', '%1$d قيد التحميل'),
 'favourite_reciters': ('Favourite reciters', 'القرّاء المفضلون'), 'favourite_surahs': ('Favourite Surahs', 'السور المفضلة'),
 'favourite_recitations': ('Favourite recitations', 'التلاوات المفضلة'),
 'listening_history': ('Listening history', 'سجل الاستماع'), 'listening_history_sub': ('Everything you\'ve played', 'كل ما استمعت إليه'),
 'playlists': ('Your collections', 'مجموعاتك'), 'playlist_new': ('New collection', 'مجموعة جديدة'),
 'playlists_empty': ('Group recitations for mornings, before sleep or Ramadan.', 'اجمع تلاواتك للصباح أو قبل النوم أو لرمضان.'),
 'playlist_name_hint': ('Name', 'الاسم'),
 'playlist_empty_title': ('This collection is empty', 'هذه المجموعة فارغة'),
 'playlist_empty_body': ('Use “Add to playlist” on any recitation.', 'استخدم «إضافة إلى مجموعة» من أي تلاوة.'),
 'shuffle': ('Shuffle', 'عشوائي'), 'reorder': ('Reorder', 'ترتيب'), 'done': ('Done', 'تم'),
 'move_up': ('Move up', 'تحريك لأعلى'), 'move_down': ('Move down', 'تحريك لأسفل'),
 'rename': ('Rename', 'إعادة التسمية'), 'delete_playlist': ('Delete collection', 'حذف المجموعة'),
 'delete_playlist_body': ('“%1$s” will be deleted. Your downloads are kept.', 'سيتم حذف «%1$s». تبقى التحميلات كما هي.'),
 'delete': ('Delete', 'حذف'), 'save': ('Save', 'حفظ'), 'cancel': ('Cancel', 'إلغاء'), 'clear': ('Clear', 'مسح'),
 'empty_fav_reciters': ('No favourite reciters yet', 'لا يوجد قرّاء مفضلون بعد'),
 'empty_fav_surahs': ('No favourite Surahs yet', 'لا توجد سور مفضلة بعد'),
 'empty_fav_recitations': ('No favourite recitations yet', 'لا توجد تلاوات مفضلة بعد'),
 'empty_fav_hint': ('Tap the heart to keep something here.', 'اضغط على القلب لحفظه هنا.'),
 'history_empty': ('Nothing played yet', 'لم تستمع إلى شيء بعد'),
 'clear_history_title': ('Clear listening history?', 'مسح سجل الاستماع؟'),
 'recording_unavailable': ('Recording unavailable', 'التسجيل غير متاح'),
 # Downloads
 'storage_used': ('%1$s used by Rehla', 'تستخدم رحلة %1$s'), 'storage_free': ('%1$s free on this device', '%1$s متاحة على الجهاز'),
 'low_storage_warning': ('Your device is running low on storage.', 'مساحة التخزين على جهازك منخفضة.'),
 'downloads_empty_title': ('No downloads yet', 'لا توجد تحميلات بعد'),
 'downloads_empty_body': ('Download a Surah to listen without a connection.', 'حمّل سورة للاستماع إليها دون اتصال.'),
 'downloading': ('Downloading', 'قيد التحميل'),
 'dl_waiting': ('Waiting', 'في الانتظار'), 'dl_starting': ('Starting', 'يبدأ'), 'dl_paused': ('Paused at %1$d%%', 'متوقف عند %1$d٪'),
 'dl_failed': ('Couldn\'t download. Tap retry.', 'تعذّر التحميل. اضغط لإعادة المحاولة.'),
 'n_selected': ('%1$d selected', 'تم تحديد %1$d'),
 'delete_all_for_reciter': ('Delete all downloads for this reciter', 'حذف كل تحميلات هذا القارئ'),
 'remove_downloads_title': ('Remove downloads?', 'حذف التحميلات؟'),
 # Prayer
 'prayer_fajr': ('Fajr', 'الفجر'), 'prayer_sunrise': ('Sunrise', 'الشروق'), 'prayer_dhuhr': ('Dhuhr', 'الظهر'),
 'prayer_asr': ('Asr', 'العصر'), 'prayer_maghrib': ('Maghrib', 'المغرب'), 'prayer_isha': ('Isha', 'العشاء'),
 'next_prayer': ('Next prayer', 'الصلاة القادمة'), 'starts_in': ('in %1$s', 'بعد %1$s'),
 'hijri_date': ('%1$d %2$s %3$d AH', '%1$d %2$s %3$d هـ'),
 'prayer_no_location_title': ('Set your location', 'حدّد موقعك'),
 'use_my_location': ('Use my location', 'استخدم موقعي'), 'locating': ('Finding your location…', 'جارٍ تحديد موقعك…'),
 'choose_city': ('Choose a city', 'اختر مدينة'), 'current_location': ('Current location', 'الموقع الحالي'),
 'change': ('Change', 'تغيير'),
 'locate_no_permission': ('Location permission was not granted. You can choose a city instead.', 'لم يُمنح إذن الموقع. يمكنك اختيار مدينة بدلًا من ذلك.'),
 'locate_disabled': ('Location is turned off on this device. Turn it on, or choose a city.', 'خدمة الموقع متوقفة على الجهاز. فعّلها أو اختر مدينة.'),
 'locate_failed': ('Couldn\'t find your location. Try again outdoors, or choose a city.', 'تعذّر تحديد موقعك. حاول مجددًا أو اختر مدينة.'),
 'calculated_with': ('%1$s · Asr: %2$s', '%1$s · العصر: %2$s'),
 'notifications_blocked': ('Notifications are blocked for Rehla in system settings.', 'الإشعارات محظورة لرحلة في إعدادات النظام.'),
 'prayer_settings': ('Prayer settings', 'إعدادات الصلاة'),
 'location': ('Location', 'الموقع'), 'not_set': ('Not set', 'غير محدد'),
 'calculation_method': ('Calculation method', 'طريقة الحساب'), 'asr_calculation': ('Asr calculation', 'حساب العصر'),
 'asr_standard': ('Standard', 'الجمهور'), 'asr_hanafi': ('Hanafi', 'الحنفي'),
 'asr_explainer': ('Standard (Shafiʿi, Maliki, Hanbali): shadow equals the object\'s length. Hanafi: twice its length, so Asr is later.', 'الجمهور (الشافعي والمالكي والحنبلي): ظل الشيء مثله. الحنفي: مثلاه، فيتأخر العصر.'),
 'high_latitude': ('High-latitude rule', 'قاعدة خطوط العرض العليا'),
 'high_lat_auto': ('Automatic', 'تلقائي'), 'high_lat_middle': ('Middle of the night', 'منتصف الليل'),
 'high_lat_seventh': ('One-seventh of the night', 'سُبع الليل'), 'high_lat_angle': ('Twilight angle', 'زاوية الشفق'),
 'manual_adjustments': ('Manual adjustments', 'تعديلات يدوية'), 'minutes_short': ('%1$s min', '%1$s د'),
 'display': ('Display', 'العرض'), 'use_24h': ('24-hour time', 'نظام 24 ساعة'),
 'hijri_adjustment': ('Hijri date adjustment', 'تعديل التاريخ الهجري'),
 'notifications': ('Notifications', 'الإشعارات'),
 'exact_alarms_title': ('Allow on-time alerts', 'السماح بالتنبيه في الوقت المحدد'),
 'exact_alarms_body': ('Without this, Android may deliver prayer notifications a few minutes late.', 'بدون هذا الإذن قد يتأخر إشعار الصلاة بضع دقائق.'),
 'search_city': ('Search for a city', 'ابحث عن مدينة'), 'search_city_hint': ('City name', 'اسم المدينة'),
 'no_city_found': ('No matching place found.', 'لم يُعثر على مكان مطابق.'),
 'city_search_unavailable': ('City search isn\'t available on this device. Enter coordinates instead.', 'البحث عن المدن غير متاح على هذا الجهاز. أدخل الإحداثيات.'),
 'enter_coordinates': ('Enter coordinates', 'إدخال الإحداثيات'),
 'place_name': ('Place name (optional)', 'اسم المكان (اختياري)'), 'latitude': ('Latitude', 'خط العرض'), 'longitude': ('Longitude', 'خط الطول'),
 'method_umm_al_qura': ('Umm al-Qura University, Makkah', 'جامعة أم القرى، مكة المكرمة'),
 'method_mwl': ('Muslim World League', 'رابطة العالم الإسلامي'),
 'method_egyptian': ('Egyptian General Authority of Survey', 'الهيئة المصرية العامة للمساحة'),
 'method_karachi': ('University of Islamic Sciences, Karachi', 'جامعة العلوم الإسلامية، كراتشي'),
 'method_isna': ('Islamic Society of North America (ISNA)', 'الجمعية الإسلامية لأمريكا الشمالية'),
 'method_dubai': ('Dubai', 'دبي'), 'method_kuwait': ('Kuwait', 'الكويت'), 'method_qatar': ('Qatar', 'قطر'),
 'method_singapore': ('Singapore', 'سنغافورة'),
 'method_turkey': ('Diyanet, Türkiye', 'رئاسة الشؤون الدينية، تركيا'),
 'method_moonsighting': ('Moonsighting Committee Worldwide', 'لجنة رؤية الهلال العالمية'),
 'channel_prayer': ('Prayer times', 'مواقيت الصلاة'),
 'channel_prayer_desc': ('A notification when a prayer time begins', 'إشعار عند دخول وقت الصلاة'),
 'notif_prayer_title': ('It\'s time for %1$s', 'حان الآن وقت %1$s'),
 # Settings
 'settings_title': ('Settings', 'الإعدادات'), 'appearance': ('Appearance', 'المظهر'),
 'theme_system': ('System', 'النظام'), 'theme_dark': ('Dark', 'داكن'), 'theme_light': ('Light', 'فاتح'),
 'language': ('Language', 'اللغة'), 'audio': ('Audio', 'الصوت'),
 'default_reciter': ('Default reciter', 'القارئ الافتراضي'),
 'default_reciter_auto': ('Automatic: your favourites first', 'تلقائي: المفضلون أولًا'),
 'autoplay_next': ('Play next Surah automatically', 'تشغيل السورة التالية تلقائيًا'),
 'autoplay_next_sub': ('Continue through the queue', 'المتابعة في قائمة التشغيل'),
 'wifi_only': ('Download on Wi‑Fi only', 'التحميل عبر Wi‑Fi فقط'),
 'wifi_only_sub': ('Turn off to allow mobile data', 'أوقفه للسماح ببيانات الجوال'),
 'auto_download_favourites': ('Download favourites automatically', 'تحميل المفضلة تلقائيًا'),
 'auto_download_favourites_sub': ('Save a recitation for offline when you favourite it', 'حفظ التلاوة دون اتصال عند إضافتها للمفضلة'),
 'audio_quality': ('Audio quality', 'جودة الصوت'),
 'audio_quality_sub': ('Each provider publishes one quality; Rehla always uses it.', 'يوفّر كل مصدر جودة واحدة، وتستخدمها رحلة دائمًا.'),
 'manage_storage': ('Manage storage', 'إدارة التخزين'), 'manage_storage_sub': ('See and remove downloads', 'عرض التحميلات وحذفها'),
 'general': ('General', 'عام'), 'credits': ('Credits and attribution', 'الشكر والمصادر'),
 'credits_sub': ('Audio sources, data and typefaces', 'مصادر الصوت والبيانات والخطوط'),
 'privacy_policy': ('Privacy', 'الخصوصية'), 'terms': ('Terms of use', 'شروط الاستخدام'),
 'contact': ('Contact and feedback', 'التواصل والملاحظات'), 'version': ('Version', 'الإصدار'),
 # Documents
 'credits_h1': ('Quran audio', 'تلاوات القرآن'),
 'credits_b1': ('Recitations stream from MP3Quran.net and from Quran.com by the Quran Foundation. Every recording remains the work of its reciter and the property of its publisher. Rehla does not host or redistribute audio.', 'تُبثّ التلاوات من موقع MP3Quran.net ومن Quran.com التابع لمؤسسة القرآن. كل تسجيل هو عمل قارئه وملك ناشره، ولا تستضيف رحلة أي تسجيل ولا تعيد توزيعه.'),
 'credits_h2': ('Surah information', 'بيانات السور'),
 'credits_b2': ('Surah names, verse counts and revelation details come from the Quran.com API.', 'أسماء السور وعدد آياتها ومكان نزولها من واجهة Quran.com البرمجية.'),
 'credits_h6': ('Quran text and translations', 'نص القرآن والترجمات'),
 'credits_b6': ('Uthmani text and translations from the Quran.com API: Saheeh International (Dar Abul-Qasim), Fatah Muhammad Jalandhari, and others you choose. Verse timings for read-along from MP3Quran.net and Quran.com.', 'النص العثماني والترجمات من واجهة Quran.com: صحيح إنترناشونال (دار أبي القاسم)، وفتح محمد جالندھری، وغيرها مما تختاره. توقيتات الآيات من MP3Quran.net وQuran.com.'),
 'credits_h3': ('Prayer times', 'مواقيت الصلاة'),
 'credits_b3': ('Calculated on your device with the Adhan library by Batoul Apps (MIT License). Hijri dates use the Umm al-Qura calendar.', 'تُحسب على جهازك بمكتبة Adhan من Batoul Apps (رخصة MIT). التاريخ الهجري وفق تقويم أم القرى.'),
 'credits_h4': ('Typefaces', 'الخطوط'),
 'credits_b4': ('Manrope by Mikhail Sharanda, Noto Sans Arabic by Google, and Amiri Quran by Khaled Hosny and the Amiri Project. All under the SIL Open Font License 1.1.', 'خط Manrope لميخائيل شاراندا، وNoto Sans Arabic من Google، وأميري قرآن لخالد حسني ومشروع أميري. جميعها برخصة SIL Open Font License 1.1.'),
 'credits_h5': ('Open-source software', 'برمجيات مفتوحة المصدر'),
 'credits_b5': ('Built with Android Jetpack, Media3 ExoPlayer, Room, WorkManager, Hilt, OkHttp and kotlinx.serialization under the Apache License 2.0.', 'بُني باستخدام Android Jetpack وMedia3 ExoPlayer وRoom وWorkManager وHilt وOkHttp وkotlinx.serialization برخصة Apache 2.0.'),
 'privacy_h1': ('No account, no tracking', 'بلا حساب ولا تتبّع'),
 'privacy_b1': ('Rehla has no sign-in and no analytics. What you listen to stays on your device.', 'لا تتطلب رحلة تسجيل الدخول ولا تجمع إحصاءات. ما تستمع إليه يبقى على جهازك.'),
 'privacy_h2': ('Location', 'الموقع'),
 'privacy_b2': ('If you allow it, your approximate location is used on this device to calculate prayer times. It is never sent to Rehla. City search uses your phone\'s built-in geocoding service.', 'عند السماح، يُستخدم موقعك التقريبي على الجهاز لحساب مواقيت الصلاة ولا يُرسل إلى رحلة. يعتمد البحث عن المدن على خدمة الهاتف المدمجة.'),
 'privacy_h3': ('Network requests', 'الاتصال بالإنترنت'),
 'privacy_b3': ('To list reciters and to play or download audio, the app connects directly to MP3Quran.net and Quran.com. Like any website, they receive basic request information such as your IP address.', 'لعرض القرّاء وتشغيل التلاوات وتحميلها يتصل التطبيق مباشرة بـ MP3Quran.net وQuran.com، وتصلهما معلومات الطلب الأساسية مثل عنوان IP كأي موقع.'),
 'privacy_h4': ('Your data', 'بياناتك'),
 'privacy_b4': ('Favourites, collections, history and downloads are kept in the app\'s private storage. Uninstalling Rehla removes them.', 'تُحفظ المفضلة والمجموعات والسجل والتحميلات في مساحة التطبيق الخاصة، وتُحذف بحذف التطبيق.'),
 'terms_h1': ('Personal use', 'للاستخدام الشخصي'),
 'terms_b1': ('Rehla is for personal listening. Downloads are stored inside the app for offline listening only and may not be copied or redistributed.', 'رحلة للاستماع الشخصي. تُحفظ التحميلات داخل التطبيق للاستماع دون اتصال فقط، ولا يجوز نسخها أو إعادة توزيعها.'),
 'terms_h2': ('Content', 'المحتوى'),
 'terms_b2': ('Recordings are supplied by third-party providers and remain subject to their terms and their publishers\' rights. Availability may change.', 'التسجيلات مقدّمة من جهات أخرى وتخضع لشروطها وحقوق ناشريها، وقد يتغير توفرها.'),
 'terms_h3': ('Prayer times', 'مواقيت الصلاة'),
 'terms_b3': ('Prayer times are calculations and may differ from your local mosque. Confirm locally where it matters.', 'المواقيت حسابات تقريبية وقد تختلف عن مسجدك المحلي، فتحقّق منها محليًا عند الحاجة.'),
 # Messages
 'msg_offline_playback': ('You\'re offline. Downloaded Surahs still play.', 'أنت غير متصل. السور المحمّلة تعمل.'),
 'msg_source_unavailable': ('This recording couldn\'t be loaded right now.', 'تعذّر تحميل هذا التسجيل الآن.'),
 'msg_playback_error': ('Playback stopped unexpectedly.', 'توقف التشغيل بشكل غير متوقع.'),
 'msg_playing_next': ('Playing next', 'سيُشغّل تاليًا'), 'msg_added_to_queue': ('Added to queue', 'أُضيف إلى قائمة التشغيل'),
 'msg_catalog_unavailable': ('Reciters haven\'t loaded yet. Check your connection.', 'لم يتم تحميل القرّاء بعد. تحقق من الاتصال.'),
 'msg_low_storage': ('Storage is running low.', 'مساحة التخزين منخفضة.'),
 'msg_download_queued': ('Downloading %1$d', 'جارٍ تحميل %1$d'),
 'msg_download_queued_wifi': ('%1$d queued. Downloads run on Wi‑Fi.', 'أُضيف %1$d. يتم التحميل عبر Wi‑Fi.'),
 'msg_download_not_allowed': ('This source is available for streaming only.', 'هذا المصدر متاح للاستماع المباشر فقط.'),
 'msg_already_downloaded': ('Already downloaded', 'محمّل مسبقًا'),
 'msg_download_failed_start': ('Couldn\'t start the download. Check your connection.', 'تعذّر بدء التحميل. تحقق من الاتصال.'),
 'msg_removed_downloads': ('Removed %1$d', 'تم حذف %1$d'),
 'msg_added_to_playlist': ('Added to %1$s', 'أُضيف إلى %1$s'),
 'msg_playlist_created': ('Created %1$s', 'تم إنشاء %1$s'),
 'error_title': ('Something went wrong', 'حدث خطأ'), 'retry': ('Try again', 'إعادة المحاولة'),
 # Reader
 'action_read': ('Read', 'اقرأ'), 'read_along': ('Read along', 'اقرأ مع التلاوة'),
 'home_continue_reading': ('Continue reading', 'تابع القراءة'),
 'surah_verse': ('%1$s · verse %2$d', '%1$s · الآية %2$d'),
 'reader_display': ('Text and translations', 'النص والترجمات'),
 'reader_translations': ('Translations', 'الترجمات'),
 'language_english': ('English', 'الإنجليزية'), 'language_urdu': ('Urdu', 'الأردية'),
 'reader_tap_to_download': ('Tap to download', 'اضغط للتحميل'),
 'reader_follow': ('Follow the recitation', 'متابعة التلاوة'),
 'reader_follow_sub': ('Highlight and scroll to the verse being recited', 'تمييز الآية المتلوّة والانتقال إليها'),
 'reader_no_timings': ('This recording has no verse timings, so the reader can\'t follow it. Recitations by Alafasy, Al-Shatri, Al-Ajmi and many others can.', 'لا تتوفر توقيتات الآيات لهذا التسجيل، لذا لا يمكن متابعته. تتوفر لتلاوات العفاسي والشاطري والعجمي وغيرهم.'),
 'reader_listen': ('Listen', 'استمع'), 'reader_pause': ('Pause', 'إيقاف مؤقت'), 'reader_resume': ('Resume', 'متابعة'),
 'reader_end': ('End of Surah %1$s', 'نهاية سورة %1$s'),
 'reader_play_from_here': ('Play from this verse', 'التشغيل من هذه الآية'),
 'reader_copy': ('Copy verse', 'نسخ الآية'), 'reader_share_text': ('Share as text', 'مشاركة كنص'),
 'msg_copied': ('Copied', 'تم النسخ'),
 'msg_translation_failed': ('Couldn\'t download that translation. Check your connection.', 'تعذّر تحميل الترجمة. تحقق من الاتصال.'),
 # Home redesign
 'greeting_salam': ('Assalamu Alaikum', 'السلام عليكم'),
 'greeting_welcome': ('Welcome back', 'أهلًا بعودتك'),
 'cat_all': ('All', 'الكل'), 'cat_collections': ('Collections', 'المجموعات'), 'cat_playlists': ('Playlists', 'قوائمك'), 'cat_juz': ('Juz', 'الأجزاء'),
 'home_well_loved': ('Well-loved Surahs', 'سور محبوبة'),
 'home_collections': ('Curated collections', 'مجموعات مختارة'),
 'home_recommended': ('Recommended recitations', 'تلاوات مقترحة'),
 'juz_n': ('Juz %1$d', 'الجزء %1$d'),
 'juz_starts': ('Starts at %1$s %2$d', 'يبدأ من %1$s %2$d'),
 'featured_surah_meta': ('Surah of the day', 'سورة اليوم'),
 'featured_surah_body': ('A Surah to return to today.', 'سورة تعود إليها اليوم.'),
 'featured_reciter_meta': ('Featured reciter', 'قارئ مختار'),
 'featured_collection_meta': ('Collection', 'مجموعة'),
 'featured_read_meta': ('Read along', 'اقرأ مع التلاوة'),
 'featured_read_title': ('Follow every verse', 'تابع كل آية'),
 'featured_read_body': ('The reader highlights each verse as it is recited.', 'يُبرز القارئ كل آية أثناء تلاوتها.'),
 'onboarding_name_title': ('What should we call you?', 'بماذا نناديك؟'),
 'onboarding_name_body': ('Used only for your greeting. It stays on this device.', 'يُستخدم للترحيب فقط، ويبقى على هذا الجهاز.'),
 'onboarding_name_hint': ('Your name', 'اسمك'),
 'your_name': ('Your name', 'اسمك'),
 'cd_search': ('Search', 'بحث'), 'cd_favourites': ('Favourites', 'المفضلة'),
 'quick_reading': ('Reading · verse %1$d', 'قراءة · الآية %1$d'),
 'playing_from': ('Playing from', 'يُشغَّل من'),
 'tab_browse': ('Browse', 'تصفّح'),
 'surahs_makki': ('Makki Surahs', 'السور المكية'), 'surahs_madani': ('Madani Surahs', 'السور المدنية'),
 'order_mushaf': ('Mushaf order', 'ترتيب المصحف'), 'order_revelation': ('Revelation order', 'ترتيب النزول'),
 'see_all_114': ('All 114', 'كل السور'),
 # Accessibility
 'cd_back': ('Back', 'رجوع'), 'cd_more': ('More options', 'خيارات أخرى'), 'cd_clear_search': ('Clear search', 'مسح البحث'),
 'cd_play': ('Play', 'تشغيل'), 'cd_pause': ('Pause', 'إيقاف مؤقت'), 'cd_resume': ('Resume', 'متابعة'),
 'cd_next': ('Next Surah', 'السورة التالية'), 'cd_previous': ('Previous Surah', 'السورة السابقة'),
 'cd_back_10': ('Back 10 seconds', 'رجوع 10 ثوانٍ'), 'cd_forward_10': ('Forward 10 seconds', 'تقديم 10 ثوانٍ'),
 'cd_repeat': ('Repeat', 'تكرار'), 'cd_shuffle': ('Shuffle', 'تشغيل عشوائي'),
 'cd_open_player': ('Open player', 'فتح المشغّل'), 'cd_close_player': ('Close player', 'إغلاق المشغّل'),
 'cd_download': ('Download', 'تحميل'), 'cd_downloaded': ('Downloaded. Tap for options', 'محمّل. اضغط للخيارات'),
 'cd_pause_download': ('Pause download', 'إيقاف التحميل مؤقتًا'), 'cd_resume_download': ('Resume download', 'متابعة التحميل'),
 'cd_retry_download': ('Retry download', 'إعادة التحميل'),
 'cd_remove_from_queue': ('Remove from queue', 'إزالة من قائمة التشغيل'), 'cd_reorder': ('Drag to reorder', 'اسحب لإعادة الترتيب'),
 'cd_notify_on': ('Notify me for %1$s', 'نبّهني لصلاة %1$s'), 'cd_notify_off': ('Stop notifications for %1$s', 'إيقاف تنبيه %1$s'),
 'cd_minus_minute': ('One minute earlier', 'دقيقة أبكر'), 'cd_plus_minute': ('One minute later', 'دقيقة أبطأ'),
 'cd_minus_day': ('One day back', 'يوم للخلف'), 'cd_plus_day': ('One day forward', 'يوم للأمام'),
}

P = {  # plurals: key: ({en quantity: text}, {ar quantity: text})
 'verses': ({'one': '%d verse', 'other': '%d verses'},
            {'zero': '%d آية', 'one': 'آية واحدة', 'two': 'آيتان', 'few': '%d آيات', 'many': '%d آية', 'other': '%d آية'}),
 'surahs': ({'one': '%d Surah', 'other': '%d Surahs'},
            {'zero': '%d سورة', 'one': 'سورة واحدة', 'two': 'سورتان', 'few': '%d سور', 'many': '%d سورة', 'other': '%d سورة'}),
 'reciters': ({'one': '%d reciter', 'other': '%d reciters'},
              {'zero': '%d قارئ', 'one': 'قارئ واحد', 'two': 'قارئان', 'few': '%d قرّاء', 'many': '%d قارئًا', 'other': '%d قارئ'}),
 'recordings': ({'one': '%d recording', 'other': '%d recordings'},
                {'zero': '%d تسجيل', 'one': 'تسجيل واحد', 'two': 'تسجيلان', 'few': '%d تسجيلات', 'many': '%d تسجيلًا', 'other': '%d تسجيل'}),
 'recitations': ({'one': '%d recitation', 'other': '%d recitations'},
                 {'zero': '%d تلاوة', 'one': 'تلاوة واحدة', 'two': 'تلاوتان', 'few': '%d تلاوات', 'many': '%d تلاوة', 'other': '%d تلاوة'}),
 'continue_with_n': ({'one': 'Continue with %d', 'other': 'Continue with %d'},
                     {'zero': 'متابعة', 'one': 'متابعة بقارئ واحد', 'two': 'متابعة بقارئَين', 'few': 'متابعة بـ%d قرّاء', 'many': 'متابعة بـ%d قارئًا', 'other': 'متابعة بـ%d قارئ'}),
 'remove_downloads_body': ({'one': 'This Surah will be removed from your device.', 'other': '%d Surahs will be removed from your device.'},
                           {'zero': 'لن تُحذف أي سورة.', 'one': 'ستُحذف هذه السورة من جهازك.', 'two': 'ستُحذف سورتان من جهازك.', 'few': 'ستُحذف %d سور من جهازك.', 'many': 'ستُحذف %d سورة من جهازك.', 'other': 'ستُحذف %d سورة من جهازك.'}),
}

A = {
 'hijri_months': (
   ['Muharram', 'Safar', 'Rabiʿ al-Awwal', 'Rabiʿ al-Thani', 'Jumada al-Ula', 'Jumada al-Akhirah', 'Rajab', 'Shaʿban', 'Ramadan', 'Shawwal', 'Dhu al-Qaʿdah', 'Dhu al-Hijjah'],
   ['محرم', 'صفر', 'ربيع الأول', 'ربيع الآخر', 'جمادى الأولى', 'جمادى الآخرة', 'رجب', 'شعبان', 'رمضان', 'شوال', 'ذو القعدة', 'ذو الحجة']),
}

def x(s):
    s = escape(s).replace("'", "\\'").replace('"', '\\"')
    return s

def write(path, idx):
    out = ['<?xml version="1.0" encoding="utf-8"?>', '<!-- Generated by tools/strings.py. Edit that file, not this one. -->', '<resources>']
    for k, v in S.items():
        out.append(f'    <string name="{k}">{x(v[idx])}</string>')
    for k, v in P.items():
        out.append(f'    <plurals name="{k}">')
        for q, t in v[idx].items():
            out.append(f'        <item quantity="{q}">{x(t)}</item>')
        out.append('    </plurals>')
    for k, v in A.items():
        out.append(f'    <string-array name="{k}">')
        out += [f'        <item>{x(t)}</item>' for t in v[idx]]
        out.append('    </string-array>')
    out.append('</resources>\n')
    pathlib.Path(path).write_text('\n'.join(out), encoding='utf-8')

root = pathlib.Path(__file__).resolve().parent.parent
used = {'string': set(), 'plurals': set(), 'array': set()}
for f in (root / 'app/src/main/java').rglob('*.kt'):
    for t, k in re.findall(r'R\.(string|plurals|array)\.([a-zA-Z0-9_]+)', f.read_text()):
        used[t].add(k)
missing = (used['string'] - S.keys()) | (used['plurals'] - P.keys()) | (used['array'] - A.keys())
unused = (S.keys() - used['string'] - {'app_name'}) | (P.keys() - used['plurals'])
# Placeholders must match between languages.
for k, (en, ar) in S.items():
    if sorted(re.findall(r'%\d\$[sd]', en)) != sorted(re.findall(r'%\d\$[sd]', ar)):
        missing.add(f'{k} (placeholder mismatch)')
if missing:
    sys.exit('Missing or broken strings: ' + ', '.join(sorted(missing)))
if unused:
    print('Unused strings:', ', '.join(sorted(unused)))
write(root / 'app/src/main/res/values/strings.xml', 0)
write(root / 'app/src/main/res/values-ar/strings.xml', 1)
print(f'Wrote {len(S)} strings, {len(P)} plurals, {len(A)} arrays in 2 languages.')
