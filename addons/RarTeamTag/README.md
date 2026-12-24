# RarTeamTag

Small add-on for LxTeams + PlaceholderAPI (Paper/Leaf).

- `/team create &c&lNAME` or `&#RRGGBB`, `/team color <codes|reset>` (owner only)
- repairs the LxTeams rename bug and blocks offensive team names
- placeholders: `%rarteam_tag%`, `%rarteam_name%`, `%rarteam_board%`, `%rarteam_country%`

Countries come from the DB-IP "IP to Country Lite" CSV (CC BY 4.0, https://db-ip.com), saved as
`plugins/RarTeamTag/dbip-country-lite.csv`. The file is not part of this repo. Lookups happen on the server.

Build: compile `src` against the server jar, LxTeams and PlaceholderAPI, then jar it together with `plugin.yml`.
