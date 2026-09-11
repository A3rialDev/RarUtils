# RarSMP Staff Application System

A Minecraft-styled Helper application website plus a Discord review bot.

## Parts

| Folder | What it is | Where it runs |
|---|---|---|
| `index.html`, `server.js` | The apply website | your PC (localhost) or any host |
| `discord-bot/` | The review bot | your Pterodactyl server `goliath-discord-rarsmpv1` |

## 1. Run the website

```
node server.js
```

Open http://localhost:3000

Every submission is saved to `applications.json` next to `server.js`, and also
forwarded to the Discord bot if it is reachable (see step 3).

## 2. Set up the Discord bot (Pterodactyl)

1. Upload the `discord-bot/` folder contents to your `goliath-discord-rarsmpv1` server.
2. In the Pterodactyl console run `npm install` (or set the startup to install deps).
3. Edit `config.json`:
   - `token`: your bot token (Discord Developer Portal > Bot > Reset Token)
   - `guildId`: your Discord server ID (right click server icon > Copy Server ID)
   - `port`: an extra allocated port on your Pterodactyl server (default 8130).
     Add an allocation for it in the panel if needed.
   - `secret`: any long random string. Must match `site-config.json` on the website side.
   - `helperRoleName`: the exact name of the role given on accept (default `Helper`).
4. Bot permissions needed: Manage Roles, Send Messages, Embed Links.
   In Server Settings > Roles, drag the bot's role ABOVE the Helper role or it
   cannot assign it.
5. Start the bot. In Discord run `/setchannel #applications` to choose where
   new applications get posted (needs Manage Server permission).

## 3. Connect website to bot

Edit `site-config.json` next to `server.js`:

```json
{
  "botUrl": "http://YOUR-PTERO-IP:8130/apply",
  "secret": "the same secret as in the bot config.json"
}
```

Restart `node server.js`. If the bot is offline, applications are still saved
locally to `applications.json`; only the Discord post is skipped.

## 4. Review flow in Discord

Each application arrives as an embed with three buttons (reviewers need the
Manage Roles permission):

- **ACCEPT**: gives the Helper role and DMs the applicant an acceptance embed.
- **SEND IN TRIAL**: gives the Helper role and DMs the applicant that they are
  on a 2 week trial and must prove they are worthy.
- **DENY**: DMs the applicant a denial embed (reapply in 30 days).

The bot finds the member by the Discord username typed into the application.
If it cannot find them, you get an UNKNOWN USER message with a
**TYPE IN RIGHT USER** button: type the correct username in the popup and the
same action runs against the corrected user.

All DMs are embeds with the server logo. If the applicant's DMs are closed,
the reviewer is told so in the status.

## Notes

- Age is a slider on the site; under 13 cannot submit, and `server.js` also
  rejects under 13 server side.
- The background is the official Minecraft 1.20 title screen panorama, and the
  button click is the actual Minecraft `click.ogg`, both pulled from Mojang's
  public asset CDN. Item icons are real game item textures.
- Questions live in the `SCENARIOS` array in `index.html`.
