# 🗳️ Twitch Poll Bot

Run polls in your Twitch chat and show live results on stream. Viewers vote just by typing an answer in chat.

- **Click-to-start polls** from a simple control panel (or with `!startpoll` in chat)
- **Live results on stream** with a transparent overlay for OBS / Streamlabs
- **Auto-close timer** (30 s to 10 min) and a 🏆 winner announcement in chat
- Viewers vote by typing the answer **or its number**, and can change their mind
- Only **you and your mods** can start or end polls

---

## 🚀 Getting started (streamers)

### 1. Download

Go to the [**Releases**](../../releases) page and download the zip for your computer:

| Computer | Download |
|---|---|
| Windows | `TwitchPollBot-Windows.zip` |
| Mac | `TwitchPollBot-Mac.zip` |
| Linux | `TwitchPollBot-Linux.zip` |

Nothing else to install. Java is already included.

### 2. Start it

- **Windows:** unzip, open the `TwitchPollBot` folder, double-click **`TwitchPollBot.exe`**.
  If Windows shows *"Windows protected your PC"*, click **More info → Run anyway**.
- **Mac:** unzip, then **right-click `TwitchPollBot.app` → Open → Open**
  (only needed the first time, because the app isn't from the App Store).
- **Linux:** unzip and run `TwitchPollBot/bin/TwitchPollBot`.

Your browser opens the control panel automatically. If it doesn't, go to **http://localhost:8080**.

### 3. Connect Twitch

Click **Connect with Twitch** and accept. That's it: no tokens, no config files.
The bot remembers your login, so next time it connects by itself.

### 4. Add the poll to your stream (once)

In OBS: **Sources → + → Browser**, paste `http://localhost:8080/overlay`, set **Width 800 / Height 600**, click OK.
The overlay is invisible until a poll starts, and shows the final results for 15 seconds after it ends.

### 5. Run a poll

Type your question and answers in the control panel and press **Start poll**. Or in chat:

```
!startpoll "What should we play next?" minecraft,fortnite,just chatting
!endpoll
```

Viewers type `fortnite` or `2` to vote.

> Keep the bot running while you stream. On Windows, closing the black window stops it.

### Troubleshooting

| Problem | Fix |
|---|---|
| Control panel says **Login expired** | Click **Reconnect with Twitch**. Twitch logins expire after a while. |
| **Couldn't reach Twitch** | Check your internet connection and click **Try again**. |
| Bot doesn't react in chat | Check the channel name under **Settings** in the control panel. |
| Page won't load | The bot isn't running. Start it again. |
| Want to start over | Click **Log out** under Settings. |

Your settings are stored in `.twitch-poll-bot/settings.properties` in your user folder.

---

## 🛠️ For the developer

### One-time: give the app your Twitch Client ID

So that streamers only have to click "Connect with Twitch", the app ships with your Twitch app's Client ID.
A Client ID is public and safe to put in the code. **Never** commit a Client *Secret*; the app doesn't use one.

1. Go to <https://dev.twitch.tv/console/apps> → your app → **Manage**.
2. Under **OAuth Redirect URLs** add exactly: `http://localhost:8080/auth/callback`
3. Set **Client Type** to **Public** and save.
4. Copy the **Client ID** into `src/main/resources/application.properties`:
   ```properties
   twitch.client.id=${TWITCH_CLIENT_ID:your_client_id_here}
   ```

If no Client ID is built in, the setup page walks the user through creating their own Twitch app instead.

### Publishing a new version

Push a tag and GitHub Actions builds the Windows, Mac and Linux downloads and attaches them to a Release:

```bash
git tag v1.0.0
git push origin v1.0.0
```

### Running from source

Requires JDK 17+. Double-click `Start Poll Bot (Windows).bat` / `Start Poll Bot (Mac).command`, or:

```bash
./mvnw spring-boot:run
```

Run the tests with `./mvnw test`.

### Environment variables (optional)

| Variable | Default | Purpose |
|---|---|---|
| `PORT` | `8080` | Web port (also change the Twitch redirect URL if you change this) |
| `TWITCH_CLIENT_ID` | built-in | Override the Client ID |
| `POLL_BOT_SETTINGS_FILE` | `~/.twitch-poll-bot/settings.properties` | Where settings are saved |
| `POLL_BOT_OPEN_BROWSER` | `true` | Open the control panel on start |

### API

- `GET /api/poll/status`: current poll, results, winners, timer
- `POST /api/poll/start`: `{"question": "...", "options": ["a","b"], "durationSeconds": 60}`
- `POST /api/poll/end`, `POST /api/poll/clear`

The API only accepts changes from the bot's own pages, so other websites can't control it. The server only listens on `localhost`.

### Project structure

```
src/main/java/com/example/MyTwitchBot/
├── Controller/   PollController, SetupController, PageController, LocalOnlyFilter
├── Model/        Poll
└── Service/      PollService (poll rules), TwitchBotService (chat), SettingsStore (saved login)
src/main/resources/static/
├── setup.html, auth-callback.html   Connect-with-Twitch flow
├── dashboard.html                   Control panel
└── overlay.html                     OBS browser source
```

## License

This project is open source and available under the [MIT License](LICENSE).
