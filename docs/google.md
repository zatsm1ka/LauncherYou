# Вход через Google: что сделать один раз

В приложении нет ни ключей, ни паролей. Google узнаёт LauncherYou по имени пакета и подписи, поэтому их нужно записать в Google Cloud. Это бесплатно.

1. Открой [console.cloud.google.com](https://console.cloud.google.com) и создай проект `LauncherYou`.
2. **APIs & Services → Library**: найди **Google Drive API**, нажми **Enable**.
3. **OAuth consent screen**: External, имя `LauncherYou`, твоя почта. В Scopes добавь `.../auth/drive.appdata`.
4. Там же нажми **Publish app**. Пока приложение в режиме Testing, войти могут только те, чья почта записана в Test users.
5. **Credentials → Create credentials → OAuth client ID → Android**:
   - Package name: `com.zatsm1ka.launcheryou`
   - SHA-1: `BE:59:20:E1:6B:1E:C9:F8:3C:B4:2A:D2:9C:11:E7:05:2B:AA:71:85`

Новый APK после этого не нужен. Пока клиента нет, лаунчер пишет «Google пока не пускает эту версию LauncherYou».

Что хранится: один файл `presets.json` в скрытой папке приложения на Диске пользователя. Другие файлы LauncherYou не видит.

# Библиотека тем

Список лежит в ветке `themes`, файл `index.json`. Новая тема приходит заявкой в Issues. Посмотри название и ник, поставь метку `theme-ok`, и тема сама попадёт в список, а заявка закроется. Не подходит: просто закрой заявку.
