# Changes made to the live jars that are not in source yet

The jars on the servers are newer than this repo, so these were patched in the built classes.
**Port them into source before the next upload, or the upload undoes them.**

## RarUtils (Survival)
- `KillDingListener`: the custom `rarsmp:kill_ding` sound no longer plays.
  Tool: `Mute.java <class files>` turns `playSound` calls into no-ops (Java 25).

## RarEvents (Events)
Tool: `Edit.java <unpacked jar dir>` with `ModeNames.java` compiled into the same dir.
- the Kits button opens the kit list instead of the maps
- names: SwordPVP, MacePVP, AxePVP, UhcPVP; the kit files on the server are renamed to match (`plugins/RarEvents/kits/`)
- countdown no longer adds "Sort your kit"
- start title is a red "Fight"; the "event has started, N players" chat line is gone
- Supply Drop is now called Lootdrop, in lime; announcements are blue and not bold
- setting up an event no longer teleports anyone; fighters rise out of the map on a 3x3 platform (`Rise.java`) while the title counts 5 to 1 with ticks; waiting players are no longer pulled into the event world
- no orange: the event text is blue, `➠` replaces the triangles, and only one countdown writes to the action bar
- countdowns read 2s, 3m, 1h 5m, with no map name after them
- "(gamemode) starts in" instead of "Event starts in"; the 5..1 title is one blue, not bold, and the action bar hides meanwhile
- `»` replaced by `➠`

`Proxy.java` + `Quiet.java` patch `RarEventsProxy-1.0.0.jar` on the proxy: no network action bar for players on Events, blue instead of orange/yellow.
