# Minetopia 1.9.5

I’m OofJoa. I built this open-source city roleplay plugin out of boredom. It’s the Minetopia server I wish I could have played on when I was younger.

The original plugin code is available under the [MIT license](LICENSE). Third-party models, textures and dependencies retain their own terms.

Menus keep the vanilla chest frame and use small colored item icons. Only unused menu slots are hidden. Storage, both trade offers and the nine-slot **Trash** tray keep their normal slots.

[Download the server plugin and matching resource pack](https://github.com/Snesseye/minetopia-international/releases/tag/v1.9.5) or find both files in [release](release/).

This upgrade was built from the supplied Minetopia 1.0.1 JAR for Spigot 1.21 and Java 21. The source project includes automated tests.

**Server version 1.9.5 requires the 1.9.5 city services overlay.** The moving wheels and car bodies use separate models. Older overlays will show the wrong items. Previous Minetopia service villagers convert to player-shaped service workers when their chunks load. Regular villagers are unaffected. Back up the worlds as well as the plugin before the update.

## New in 1.9.5

- When EssentialsX is installed, Minetopia uses its economy directly. Staff can use `/eco set <player> <amount>` and check the result with `/mt balance <player>`. The HUD, ATMs, cards, rewards, shops, levels and plot sales share the Essentials balance. Whole-dollar transactions preserve cents. A negative balance has no spendable funds. Minetopia does not register a competing Vault provider while Essentials is active.
- Back up both plugins before switching economies. Local Minetopia balances stay separate and become active again if Essentials is removed. No funds are automatically combined. Resolve pending cash, card and property journals with the original provider before switching. Offline market estimates use the last saved Essentials snapshot.
- Choose a **Riviera** or **Sprint** scooter from the vehicle garage. Each has a single seat, a nine-slot trunk, a six-litre tank, and a visible top box when fitted with the spoiler upgrade. The auxiliary tank adds three litres. Both wheels roll and the front wheel steers. Car front rims face outward.
- Drivers can right-click a gasoline can from the seat, including when the engine is off. A successful refill restarts an empty vehicle. The taser charge display on its sides and rear fills one bar every two seconds until ready.

## New in 1.9.4

- Open **/mt config → Item cabinet → Equipment** for the Taser. Right-click to fire a nonlethal 10-block electrical pulse. It requires `minetopia.police` or staff permission and PvP must be enabled in the world. Solid obstacles block the shot. A hit stops movement and attacks for two seconds. Recharge takes 12 seconds and the target has 15 seconds of protection from repeat hits. Use **Settings → Police** to disable tasers.
- **Item cabinet → Street items** includes reusable Mint and Berry vapes with colored clouds and brief night vision or slow falling. Haze is a fictional smoke item with slowness and nausea. Flux is a fictional tablet with speed, then weakness. Right-click with the item in your main hand. These items share a cooldown of 12 seconds after vaping or 45 seconds after a drug item. Disable them with `services.street-items`.
- The server console can place a persistent mayor or level desk with `/city desk <world> <mayor|level> <x> <y> <z>`. Use the coordinates where the worker’s feet should be.

## New in 1.9.3

- Right-click a paper voucher from a Lucky Bag to unlock one color for one part of your profile. Open `/prefixcolor`, `/namecolor`, `/chatcolor` or `/levelcolor` in a city to select it. Use `reset` to restore the default. Duplicate vouchers stay tradeable.
- Right-click a vitamin from A through E for 10, 20, 30, 40 or 50 extra condition points, capped at your maximum. Training gains increase by 10% through 50% for the same 15 minutes. A second dose is blocked until the first expires, even after reconnecting.
- Cars can board on uneven streets and pull away from another parked car. Front wheels steer as they roll. Both helicopters have rebuilt tail and rotor assemblies.
- City staff can import reviewed housing and civic boundaries from a local survey. Civic sites remain public and cannot be purchased. See `/city import <world> check` and `/city import <world> apply` in the server console. Place `survey-<world UUID>.csv` in the plugin data folder. The header is `id,minX,minY,minZ,maxX,maxY,maxZ,markerX,markerY,markerZ,kind`. Use `home` or `civic` as the kind. Back up the data before applying a survey.

## About and updates

Players without `minetopia.about` or `minetopia.staff` see only the plugin name and version on `/about`. Authorized users also see OofJoa and a clickable [GitHub link](https://github.com/Snesseye/minetopia-international). The default `updates.hide-plugins` setting limits standard plugin and version commands for other players. Third-party commands can still reveal plugin information.

The server checks [stable releases](https://github.com/Snesseye/minetopia-international/releases/latest) shortly after startup and every six hours. Staff can run `/mt update`. Automatic updates trust this repository’s releases. The checker verifies the asset size, GitHub SHA-256 digest and plugin descriptor, then stages the JAR in the server update directory for the next normal restart. Each release selects its matching overlay. Set `updates.automatic` to false for notifications only, or disable `updates.check` for manual checks. These settings are also in the staff menu.

## Install on a test copy first

1. Stop the server and back up the entire `plugins/Minetopia` folder, world files and original JAR together.
2. Move the old Minetopia JAR out of `plugins`. Put only `Minetopia-1.9.5.jar` in that directory. Keep the existing data folder and restart.
3. Check the console for “Minetopia ready” and confirm your city count and account balances. Existing accounts, plots, cash markers and city registrations remain readable. Profiles now track net cash issued. A vacant plot has two empty access lists. Older releases require an owner, so use the matching world and plugin backups to roll back. When keys are missing or an old board frame limit is present, the plugin backs up the old settings as `config.before-1.9.5.yml` and fills in defaults. The old boards.max-tiles key is removed. Keep the existing config during upgrades. The copy in the download is a reference.
4. Sign in with `minetopia.staff` and open **/mt config**. In a new installation, select **Cities**, pick a world and give it a name. The HUD, protection, banking and hydration run in registered city worlds.
5. Under **Settings → Clock**, leave **Timezone** on `SYSTEM` for the server’s local time or enter a zone such as `Europe/Amsterdam`. Under **Scoreboard**, replace `play.example.net` with your address.

To roll back after players have used the upgrade, stop the server and restore the matching backup together. Restoring an older bank file by itself can duplicate cash.

## Install the Java 1.21–26.4 overlay

Minetopia sends the [required overlay](https://raw.githubusercontent.com/Snesseye/minetopia-international-pack/14264192f49ca33d44257e680aeeae3a846e73e4/Minetopia-1.9.5-Overlay-1.21-26.4.zip) on every join. Set **Server Resource Packs** to **Enabled** or accept the Minecraft prompt. Disable any locally installed Minetopia overlays. No separate entry in `server.properties` is needed. A decline, a loading failure or a timeout after 2,400 server ticks disconnects the player.

Only the pack ZIP is in the public download repository. The server pins the Git revision and SHA-1 `8dc6b7f3ff60983d177ebd7e71b592790c1cdb29`. If you change the pack, publish the new ZIP at a client-accessible URL and update both constants in `CityPack.java` before rebuilding the plugin.

The same ZIP supports resource formats 34 through 104. Java 1.21–1.21.3 loads a legacy section for CustomModelData 62101–62292. This section overrides the iron hoe, iron nugget, snowball, brown shulker box, lime dye, blaze rod, brick, paper, apple, bread, cookie, baked potato, cooked beef golden carrot, piston, iron and stone swords and the eight cash block materials. If another pack uses overrides on these items, merge the relevant JSON entries. From Java 1.21.4 onward custom items use Minetopia namespaced definitions. The overlay changes all droppers into trash cans, red sandstone stairs into ATMs and purpur stairs into PIN terminals. This visual change also applies outside registered cities. Only piston and barrier pairs in registered cities get a Lucky Bag machine display. Dispensers keep their usual appearance. See the [1.21.4 item model change](https://www.minecraft.net/en-us/article/minecraft-java-edition-1-21-4), [pack metadata update](https://feedback.minecraft.net/hc/en-us/articles/39966147272589-Minecraft-Java-Edition-1-21-9-The-Copper-Age) and [26.4 release notes](https://www.minecraft.net/en-us/article/minecraft-java-edition-26-4).

Minecraft's Java 1.21, 26.2 and 26.4 client parsers accepted the pack metadata and model files. This is a client resource-pack compatibility range. The server plugin still targets Spigot 1.21 and Java 21. Server startup was verified on Paper 26.4.1. Mixed-version protocol translation, multiplayer controls and final in-game views still need playtesting.

The eight original models and the new gasoline can use a small shared palette. The original fleet, the SUV and Formula bodies, helicopter cabins, Charger, Rolls-Royce, 250 GTO, wheels, tuning parts and associated textures were adapted from the supplied CommunityCraft-car-persoonlijk archive. The overlay includes standard and spoiler versions of each car. The pack also supplies the seven sidebar glyphs, the menu icons, two government worker skins and original engine sounds. It leaves out world textures and OptiFine rules. Existing ordinary lime dye still checks your own balance, and the pass issued by an ATM or staff gets the card model. New plot wands also receive their own model.

## Player commands

Open **/help**, **/mthelp** or **/mt help** for clickable player commands. Pages 1–3 cover city and plot travel, trade and property keys, then permits and replay. Click a command with an argument to fill in the player name, world or plot ID before sending it. Staff administration stays in **/mt config**.

## Finding services

Open **/mt config → Item cabinet**. Choose city supplies, street machines, currency, equipment, the vehicle garage, wardrobe, security or city guides.

For a public sign, aim at a floor block in a registered city as staff. The sign faces visitors. Staff can right-click existing boards or holograms to remove one display after confirmation. The indoor guide starts one block above the floor and uses the city color. A board and a guide can share the same anchor and persist with the world.

| Staff command | Result |
| --- | --- |
| `/cityguide bank board` | Floating City Bank artwork |
| `/cityguide townhall board` | Floating Town Hall artwork |
| `/cityguide bank guide` | ATM and card instructions |
| `/cityguide townhall guide` | Registration and level instructions |
| `/cityguide bank guide Lobby open \| Ask for a card` | Custom lines after the command, separated by a vertical bar |
| `/cityguide remove` | Remove the displays anchored to the targeted floor block |

### Institution directory

Open **Item cabinet → City guides**, choose an illustration and place the board, the five-line guide or both. Use `/cityguide warehouse both` to put both above the same floor. Repeating the command fills missing displays. Staff can remove them from the original floor with `/cityguide remove`. For console placement, run `cityguide warehouse both at graydale X Y Z` with the coordinates of the floor block.

| ID | Visitors can read about |
| --- | --- |
| `bank` | ATM deposits, withdrawals and cards |
| `townhall` | Registration, levels, property and permits |
| `fire` | Reporting fires and keeping access clear |
| `permit` | Applications, signed books and inspections |
| `police` | Incident reports, witnesses and cameras |
| `prison` | Check-in, visiting and escorts |
| `building` | Plot selection, applications and access |
| `warehouse` | Wholesale food orders for shops |

**Wholesale food** — Right-click the warehouse sign or hologram, select a case size of 16, 32 or 64, then a food and confirm. Staff sneak-click to remove the display. The case price is the vending price multiplied by quantity with a 25% discount by default, rounded up once. Change `vending.warehouse-discount-percent` from 0 to 90. The whole order must fit. Food matches Night Bite stacks so it can be resold or traded. Changes in price or leaving the counter cancel the quote.

## Lucky Bags

The bright cabinet has animated light strips and a continuous three-color particle spiral when players are nearby. Each physical prize has a 20% chance of a cosmetic glint. Edit **Settings → Lucky bags → Glow percent** to change the odds. Bank credit keeps its normal value.

Collect a kit or a sample bag from **Item cabinet → Street machines**. The kit places a piston and a barrier directly above it. Existing pairs are detected near players in registered cities. Right-click either block to review the odds and confirm the purchase. Each order costs **$250** from the buyer’s bank by default. Bags stack. Hold a bag in the main hand and right-click the air to consume one. Leave a spare slot and room for the maximum bank prize.

| Chance | Reward |
| --- | --- |
| 32% | One piece from the current clothing season |
| 20% | $50–$350 in bank credit |
| 15% | One ammunition bundle |
| 13% | Color voucher |
| 10% | Vitamin A–E |
| 8% | Swiss switchblade, combat knife or patrol baton |
| 2% | One firearm |

**Settings → Lucky bags** controls availability, price, season and prize range. The default season is 1. The season at opening determines the clothing pool. Purchases require survival or adventure mode.

## Government permits

Use **/mt config → Citizens → Permit offices** in the employee’s city. Enter the name of a player who has joined before. Select the office and confirm the appointment. Use the same screen to revoke the appointment. These appointments are local to the city and survive restarts. Staff have access to every office. Permission plugins can also grant server-wide issuing rights independently.

| Office | Templates | Optional permission |
| --- | --- | --- |
| Licensing office | Driving licence, business licence | `minetopia.permit.licensing` |
| Police service | Parking permit, firearms permit | `minetopia.permit.police` or `minetopia.police` |
| City hall | Event permit, building permit | `minetopia.permit.city` |

1. Open **/permit** or the staff **Permit desk**. Choose a template or use `/permit driving`, `/permit business`, `/permit parking`, `/permit firearms`, `/permit event` or `/permit building`.
2. Select a field in the book. Enter the answer in the private chat prompt within 60 seconds. Type `cancel` to keep the current value. The draft stays in your inventory. Open it again to resume. Validity defaults to 30 days and accepts 1–365.
3. Review the details on pages two and three and click **Sign permit**. Only the original issuer with the right office in the original city can sign. For an older book and quill use `/permit sign` while holding the draft. Only its first four pages count.
4. Give the signed book to the holder or use a trade. It shows the department, holder, terms, dates, issuer and serial. Anyone can use `/permit check` with the original in their main hand to check the book’s metadata and expiry. Permits are roleplay documents. They do not change building or gameplay permissions.

Use **Settings → Services → Permits enabled** to control issuing. Revoking a local appointment stops new signatures unless a separate server permission grants access. Already signed documents retain their expiry.

## Tab list and paid upgrades

The tab list shows the city, visible online count, player levels, names in city colors, optional titles, ping and server address. Configure it under **Settings → Scoreboard**. The tab list works independently of the sidebar. Disable **Tablist enabled** if another plugin manages the list.

A green **(+3)** by Level means you can claim three successive upgrades at Level Check. The count takes both eligibility and bank charges into account. Each upgrade changes the funds available for the next one. Earned levels depend on condition, bank savings, titles and property. Existing claimed levels stay saved. Players without a saved level start at 1.

By default, reaching levels 2–5 is free. Reaching level 6 costs $100, level 7 costs $150 and each subsequent upgrade costs $50 more than the last. Use **Settings → Services** to change **First paid level**, **First level price** and **Level price increase**. Set the first paid level to 101 for free upgrades throughout.

## Trading with another player

1. In a city, right-click a nearby player without sneaking. Choose **Trade with**. Both players need Survival or Adventure mode.
2. The recipient clicks **Accept trade** or **Decline** in chat within 30 seconds. They can also use `/trade accept Alex` or `/trade decline Alex` with the sender's name.
3. Both windows show your own offer on the left and the other player's on the right. Click a stack in your inventory to offer it, or right-click repeatedly to add one item at a time. Click an offered stack to take it back. Each side can offer up to 12 stacks. Leave one side empty for a gift.
4. Review the items, then each click **Confirm offer**. Any change clears both confirmations and starts a short review delay. Items stay in their original slots until both players confirm and the server checks the items and space on both sides.

Close either window or use `/trade cancel` to cancel. Disconnecting, moving more than six blocks apart or waiting two minutes ends the trade. Staff can adjust these defaults under **Settings → Trading**. Preserve the `trades` directory during recovery. If a save is interrupted, each player finishes their exchange when they reconnect.

## Cameras and access computers

Collect both devices under **/mt config → Security**. Right-click a solid wall on a plot where you can build. Leave one clear block in front. The computer finds cameras placed by the same player in the same city world. Right-click the camera to aim it or toggle motion recording. Right-click the computer and choose the camera by coordinates.

- **Left-click Live view or a new clip** to see a full-screen view from the lens in the real city. This also works for the current recording. The server temporarily moves the viewer into a fixed spectator view. Stay unmounted and release Shift before starting.
- **Open chat** for clickable playback controls. Use `/cctv` to show the controls again. Pause, play, skip five seconds in either direction or restart. The top bar shows the camera ID, original date, time and progress.
- **Press Shift** or click **Exit** to return to the computer. You can also use `/cctv exit`. Views close after two minutes or 30 seconds paused. Movement, other commands and inventory access are restricted during viewing. The player’s original location, game mode and flight settings are saved for recovery on reconnect.
- **Right-click** to watch the 128 × 128 monitor instead. Stay within six blocks and right-click the computer for controls. Clips from 1.7.0 only contain pixels and always open on the monitor.

New clips store camera direction, time of day, weather, the visible block states sampled at the beginning and the movement of up to 64 visible players per sample. Playback uses Minecraft’s world rendering and private animated figures with player heads, names and outfit colors. Player motion is sampled five times per second and interpolated between samples. Full-screen playback hides nearby live players and sends changed block appearances only to the viewer. Parts of the world outside the captured area reflect the current map. Changes during a clip, sign text, inventory contents, exact skins, audio and client shaders are not recorded. Use the monitor for the original pixel sequence.

A loaded camera starts recording when it sees a player within its range and finishes two seconds after the last sighting or when the clip fills. By default, each camera looks up to 16 blocks away and keeps its 12 latest clips of up to 15 seconds each. Owners can have eight cameras and four computers. Change these limits under **Settings → Security**.

Back up `security.yml`, `recordings` and the worlds together. Saved clips work after a restart. New recordings require a loaded camera chunk. Packing a computer keeps the archive. **Confirming camera removal erases its recordings.**

## Clothing and street food

**/mt config → Wardrobe** offers 30 looks across six seasons, each with a labeled helmet, jacket, leggings and boots. Click a piece or collect the complete outfit with four free slots. Staff can issue items for resale and players can trade them. Devil Red uses the same deep red throughout. Candycane pairs red headwear and leggings with white outerwear and boots. FBI Takeover includes glowing iron boots with +0.02 movement speed while worn. The clothing is unbreakable and supplies no armor bonus.

For a **Night Bite** vending machine, use **/mt config → Item cabinet**. Right-click a solid floor with two clear blocks above it. Customers right-click the machine, select a flat food icon and confirm the bank charge. Set the six prices in **Settings → Vending**. Staff can sneak and right-click to pack the machine. Do this before uninstalling to remove its two barrier blocks.

Players can fill glass bottles from protected water cauldrons without lowering the water level. Bucket and building rules still apply.

## Iron plate teleporters

Existing stations work without a setup command or database. Walk across a **heavy weighted pressure plate** made of iron. The plugin reads both faces of signs up to three blocks above the plate, directly above or one block north, south, east or west. It also checks signs beside the plate at the same height. A colored title is supported. A plain sign matching the Graydale example reads

```text
[Teleporter]
GRAYDALE
-375;79;-256
-3;-95
```

The title can also be `Teleporter`. Line two is the loaded world name, matched without regard to case, or a unique registered city name. Line three contains X, Y and Z. Integer X and Z select the center of the destination block. A decimal coordinate preserves its exact position. The optional fourth line uses **pitch then yaw**. Leave it empty to keep the direction of travel.

Staff with `minetopia.staff` can write the sign by hand or use **/teleporter** for clickable command help. Ordinary players can ride without a permission.

- Aim at a solid floor with a free space behind it, an existing iron plate, or a blank sign. Run `/teleporter create GRAYDALE -375 79 -256 -95 -3`. On the floor this builds a plate and a sign facing you. On a sign it fills in the text, leaving the plate placement to you. The command accepts optional **yaw then pitch** and writes the legacy order automatically.
- Aim at an existing sign and run `/teleporter set <world> <x> <y> <z> [yaw pitch]` to change it.
- Aim at the plate or sign and run `/teleporter inspect` to check the destination.

The server checks world availability, generated terrain, border, plot access and safe footing. It can adjust the landing one block up or down. Dismount first. Handcuffed players and spectators cannot travel. Stepping onto a second plate on arrival does not immediately trigger a return trip. Step off before using it again.

## Plot directory

Use `/plottp` for all plots or `/plottp free` for vacant plots. Click the links to page through results, see owners and members or travel. Use `/plottp info <id> [page]` for details and `/plottp <id>` to travel directly. Use `/plottp go <id>` for a name that conflicts with a subcommand. Visitors to locked properties land outside. Travel requires a safe landing, and is unavailable while mounted or handcuffed.

## Staff controls

| Menu | What staff can do |
| --- | --- |
| Cities | Register or disable a loaded city, select its color and assign a mayor. |
| Properties | Get a wand, import a WorldEdit selection, create an assigned or vacant plot, edit market settings, inspect keys, change owners and members, expand or delete. |
| Citizens | Set bank balances and condition, issue currency and manage titles. |
| Service NPCs | Place a mayor or a level guide at your feet, or remove the nearest service NPC within five blocks. |
| Item cabinet | Get the plot wand, ATM, payment terminal, bank pass, water, dropper, suitcase, handcuffs, all four guns, cartridges, service kits and every configured cash denomination. Cash issuance needs confirmation. |
| Image boards | Get the selector brick, review the steps and change the frame glow and download settings. |
| Vehicle garage | Issue individual cars, 5 L, 10 L or 20 L cans and all six tuning parts. Open Driving settings to adjust the defaults. |
| Settings | Edit the sidebar, clock, chat, condition, hydration, public controls, plot limits, bank, payments, autosave, gun stats, services, car settings and custom item names. |
| Building access | Operators and staff can edit city streets, signs and private property immediately. This does not grant shop payment rights. |

Click a setting to toggle it or enter its new value in the chat prompt. Use `cancel` to exit. Text prompts expire after a minute. Vault registration changes require a restart. Changing the material or value of a cash denomination invalidates previously issued blocks of that denomination. Exchange them before making that change.

## Handcuffs and escorts

Get **Handcuffs** from **/mt config → Item cabinet**. Grant officers **minetopia.police**. Staff with **minetopia.staff** can use them as well. **Settings → Police** lets you disable the feature, allow anyone carrying the item, change the follow distance or set an automatic release time in seconds. Zero leaves the escort active until release.

1. In a city, hold the cuffs in your main hand and punch another player. The hit deals no damage. The player sees “You're handcuffed” and receives blindness. This requires a melee event allowed by the server's PvP rules.
2. Walk to the station. The player follows your recorded route, including turns. The default leash is 1.65 blocks. If the escort gets stuck, the plugin tries a previously occupied, clear spot along the route.
3. At the cell, punch or right-click the player with the cuffs to release them. Sneak and right-click with the cuffs to release your escort without aiming. Staff can also release someone else's escort with cuffs.
4. Only one person can be escorted at a time by each officer. Escorts are on foot. Disconnecting, dying, changing worlds, long teleports, entering a vehicle or losing police access ends the escort. No jail timer is imposed. Use the cell's normal access controls after release.

## Vacant properties

Use **Properties → Create** and enter only a plot ID, or use **/plot create shop1** after selecting the corners. **/plot create shop1 vert** spans the world height. **/plot create shop1 Alex vert** still assigns a player. Removing the last owner is allowed. A property with members but no owners stays reserved until staff remove the remaining keys.

Owners can stand inside their plot, open **/plotinfo**, choose **Add member** or **Add owner**, select a visible online player and confirm. A co-owner can change ownership. For known offline players use `/plot member add <name>` or `/plot owner add <name>`. Sign editing follows building rights, including staff bypass. Public interaction alone does not grant sign access.

A plot with no owners and no members remains protected. Stand inside it or on its selected floor and run **/plotinfo**. Review the lot size, price and available funds. Click **Buy plot** and **Confirm purchase** to pay with your bank balance. This is a city sale and the payment leaves circulation. The buyer becomes the sole owner. If the price changes, a new review is required. A second buyer cannot buy the same lot.

**Properties → Market settings** controls the following defaults.

| Setting | Default | Effect |
| --- | ---: | --- |
| Standard share percent | 35 | Starting percentage of average wealth for a 10 × 10 × 5 lot before the supply adjustment |
| Minimum price | $100 | Lowest listing price |
| Maximum price | $1,000,000,000 | Highest listing price |
| Opening cash | $0 | Estimate of physical money already circulating when upgrading to 1.5.0 |

Prices use the total bank balances of all saved and live profiles, plus estimated cash in circulation, divided by the number of profiles. The estimate tracks minting and withdrawals, subtracts deposits and accounts for marked notes discarded in the Minetopia trash. Cash destroyed by the world or external plugins can cause drift. When upgrading, enter only the estimated pre-upgrade physical cash in **Opening cash**. The plugin already counts bank balances. A fresh server can leave this at zero.

The model weighs footprint more heavily than height. A full-height claim adds at most 36% over the same land with five blocks of height. More occupied properties and fewer vacant listings per player raise the local price. These are in-game estimates. After a storage error, preserve **property-sale.yml** and repair storage before restarting. The recovery record contains the final balance and owner.

## Image boards for shops

1. Build a solid vertical wall with air in front in a registered city. With **minetopia.staff**, use **/mt config → Image boards** and take the **Board selector** brick.
2. Hold it in your main hand. Right-click the outward side of one corner block, then the opposite corner on the same flat face. Either diagonal works. For one frame click the same spot twice. Sneak-click a wall to reset the first corner.
3. When prompted, paste a public direct HTTPS image URL in chat within 60 seconds. Use a short URL that fits Minecraft chat. Use the actual image, as gallery pages and redirects are rejected. Keep passwords and private tokens out of links. Stay within 12 blocks of the board while it loads.
4. The plugin fits the whole picture inside the rectangle with dark margins if needed. A 3 × 2 board displays 384 × 256 map pixels. Matching this ratio avoids borders. Minecraft's map palette can change colors and small text. Use PNG, JPEG, WebP or GIF. Animated files use the first frame. Source files are limited to 6 MB by default, 16 megapixels and 8192 pixels per side. You can adjust the download size in Settings → Boards. There is no configured frame count or wall dimension limit. The server still needs memory, map IDs and disk space for every frame. Large boards use batches of up to 12 frames per tick. Stay online in the same city world until you see the saved message.
5. Right-click a frame as staff to replace the image or remove the board. Replacement reuses the map IDs. Removal keeps the wall. Other players can view the board without the overlay.

The plugin saves the map pixels, position and map IDs in **plugins/Minetopia/boards**. Changes at the remote address do not auto-refresh. Back up this folder with the world and its map data. Keep fixed item frames out of cleanup rules. The plugin downloads on a worker thread and checks the resolved destination addresses. A server firewall can further restrict outbound HTTPS.

## Cars and gasoline

Staff can open **/mt config → Vehicle garage** to issue cars and supplies. The original four cars seat one driver each. The compact is 3.46 blocks long, the Corvette 4.36, the Mustang 4.48 and the Ram pickup 4.85. Top speeds default to 11, 18, 16 and 13 blocks per second respectively.

1. Hold a car item in your main hand and right-click the top of a flat road in a registered city. The car faces your direction. Leave room around it, clear of walls, other cars and plots you cannot access.
2. New cars start empty. You can sit in the driver's seat while empty. Right-click with a gasoline can from the driver’s seat or use it on your parked car. The 40 L tank accepts only what fits. A partially used can shows its remaining litres and a completely used can disappears. A litre normally covers 250 blocks. Idling costs no fuel.
3. Right-click with an empty hand to take the driver's seat. Press **W** to accelerate and **S** to brake and reverse. Steer with **A/D**, brake with **Space** and park by pressing **Shift**. Try **F5** for a better view. Speed and remaining litres appear beside the clock. An empty tank stops propulsion and leaves you seated. Cars roll over carpet, snow, slabs and single-block curbs.
4. On older servers without the player input API, use the swap-hand key (**F** by default) to cycle through drive, brake, reverse and brake. Steer by looking in the desired direction. The message on boarding identifies the available controls.
5. Right-click a parked car with a part to install it. Sneak and right-click to open the garage, inspect the range and performance, install or remove parts, refuel or select **Pack car**. Leave an empty inventory slot for a returned part or car.

Drive over a ledge to leave the road. Once the underside clears the lip, gravity pulls the chassis down to the next surface. Wheels stay attached to their own axles. Landing checks include the body, loaded terrain, other vehicles and plot boundaries. Placement still needs a level surface.

### Extra vehicles

- **Atlas and Summit SUVs** seat four. Board as driver first. While stopped, three passengers can right-click to join the rear bench. Shift exits. Parking releases passengers.
- **Charger 70, Rolls-Royce and 250 GTO** are single-driver models with working axles and individual trunk sizes.
- **Formula 1** has a 5.80 × 2.20 block footprint, a centered cockpit and defaults to 22 blocks per second.
- **Falcon and Rescue helicopters** use gasoline, including while hovering. Allow space for the rotor. Use W/S to fly, A/D to turn, Space or look up to climb and look down to descend. Level your view to hover. Land before pressing Shift. Flight needs direct seat movement on a mapped server. An unattended aircraft descends until obstructed.
- Get upgrades and cans under **Vehicle garage → Tuning & fuel**.

### Trunks

Sneak and right-click a parked car, then choose **Trunk**. The car owner or staff can open it. Click a stack to move it, or right-click to move one item. Only one person can open a given trunk at a time. Moving away, packing the car or starting a drive closes it. You cannot put a car directly into a trunk.

| Vehicle | Storage slots |
| --- | ---: |
| City compact | 9 |
| Corvette | 18 |
| Mustang | 27 |
| Ram pickup | 54 |
| Atlas SUV | 45 |
| Summit SUV | 36 |
| Formula 1 | 9 |
| Charger 70 | 27 |
| Rolls-Royce | 36 |
| 250 GTO | 18 |
| Falcon helicopter | 18 |
| Rescue helicopter | 27 |

Contents follow the car ID through packing, tuning, restarts and transfers. **Empty the trunk before selling if you want to keep your items.** Back up **plugins/Minetopia/trunks** with your world and plugin data. Cars placed before this update start with empty storage.

### Tuning and driving

| Part | Default effect |
| --- | --- |
| V8 engine | 35% more acceleration |
| Sport transmission | 20% higher top speed |
| Performance brakes | 60% more braking force |
| Fuel injection | 30% more range per litre |
| Auxiliary tank | 20 L extra capacity. Use any fuel above the base capacity before removing it. |
| Rear spoiler | Visible wing and 15% faster steering |

The driver, chassis and both axles travel on the same seat while driving. Each model has its own seat height. The car reads road height at both ends and pitches with the curb, including when parked. Existing parked cars use the new seating when you enter them. The wheels turn with distance and change direction in reverse. Each car has a single centered steering wheel. On servers with WASD support, **F** also starts cruise mode. Look to steer. Further presses brake, reverse and return to WASD. The driving system samples the ground under the car for carpet, slabs and single-block rises. Two-block walls, fences, other cars, unloaded chunks and plots without access can stop movement. Abrupt steep stairs may exceed the clearance of the wheelbase. On older server mappings the plugin falls back to native vehicle physics, which may handle steps differently.

Exhaust smoke comes from the modeled tailpipes, with one outlet on the compact and two on the other cars. It increases while driving and stops on parking. Toggle **Settings → Cars → Exhaust particles**. Nearby players hear the engine start, idle, rev and stop. **Settings → Cars → Engine sound** toggles audio. **Engine volume** accepts 0 to 1. The engine plays at 16% of its previous volume setting, including on upgraded servers. The client uses its Friendly Creatures sound slider. The pitch changes with model, speed and the V8 upgrade.

The player who places the car owns it. By default only that player and staff can drive or manage it. Disabling **Owner lock** allows other drivers. Management stays restricted. Packing keeps the car ID, trunk, fuel and parts together. Hand the packed car to another player to transfer it when they place it.

Edit **Settings → Cars** or the **cars** section of the YAML file. Starting litres apply only to new cars. Parked cars save in the world on invisible armor stands. Exclude these from entity cleanup tools. If a custom model faces backwards, try a model yaw offset of 180 degrees and move or replace the car.

## Daily play

- **HUD** — Seven colored bitmap icons use U+E580 through U+E586. Disable **Settings → Scoreboard → Pack icons** to use simple characters. Labels use the current city's color and values are white. Temperature starts at 4 plus 20 times the local Minecraft temperature in °C. A weighted 7 × 7 sample of nearby surfaces adjusts it for sand, snow, ice, water and heat sources. Daylight, sky exposure and storms also affect it. Disable **Settings → Scoreboard → Local temperature** to keep just the base reading. Spigot can show its default score numbers on the right. The plugin hides them where Paper's number formatting API is available.
- **Clock** — The action bar refreshes every second with `Date: DD-MM-YYYY     Time: HH:MM`. Daylight also follows the configured time. Disable world sync if a different plugin manages the sun. Other action bar writers can temporarily replace the clock.
- **Public spaces** — Players can use public chests, barrels, workstations, doors, controls and entities outside plots when `protection.public-controls` is enabled. Both halves of a double chest must be accessible. Block placement, breaking and destructive edits remain protected. Move any private inventory into a protected plot before rollout. Public building denials are silent. Private storage and plot devices such as trapdoors require keys. ATMs are public in cities. Only a shop’s owners and members may use its terminal to collect money. Other protection plugins can still deny access.
- **Public mining** — In survival, mine ore outside plots with a suitable pickaxe. Each successful break delivers one resource directly, awards three XP and replaces the ore with bedrock for six seconds. A full inventory stops the break. The original ore returns only if the bedrock remains. Staff can sneak to edit an ore permanently. Change **public-mining**, **ore-respawn-seconds** and **ore-xp** in Protection.
- **Plants** — Short grass, tall grass and leaves in public areas return after 60 seconds by default. They give no drops. Dirt and grass terrain blocks stay protected. Placing a block cancels regrowth even if the player later removes it. The plugin checks occupancy and plot status again before restoring and saves pending jobs on normal shutdown.
- **Jump boost** — Survival and adventure players gain Jump Boost I at 60% condition and II at 92%. With the default maximum of 250 these are 150 and 230 points. Change both percentages under **Settings → Fitness**. Other active jump effects take priority.
- **Hydration** — Players may drink plain water once every five minutes. Water adds 0.25 condition and resets the timer. After 10 minutes of active city play without water, survival and adventure players get a reminder and lose 0.1 condition per additional minute. Thirst never damages health. Offline time does not add thirst.

## Cash and cards

The ATM and staff currency screen display $1, $50, $100, $500, $1,000, $2,500, $5,000 and $10,000 banknotes. Their underlying materials are coal, copper, iron, gold, redstone, diamond, lapis and emerald blocks. Only marked currency has value. The original four or seven default denominations are expanded on upgrade. Custom tables stay unchanged and custom values outside these eight use the ordinary material with a numeric label.

New ATM notes carry the certification and issuing city bank in the lore. Any city bank can verify and deposit old or new marked money. Issuing banks are shown separately in inventory stacks. On Java 1.21.4 and newer the display changes to a thin bound stack at eight notes and a thick bundle at 32. Java 1.21–1.21.3 keeps the single-note model.

Right-click **red sandstone stairs** to open an ATM. Use marked cash for deposits and withdrawals. Collect a bank pass there or use any lime dye. Punch the air, a block or an entity with it in the main hand to check your own balance. The account follows the player holding the dye.

1. The seller right-clicks **purpur stairs** inside a plot they own or belong to. A terminal outside a plot cannot request payments. Visible customers within 10 blocks of the terminal appear as heads. The list refreshes twice a second.
2. Choose a customer. Green adds and red subtracts. Pane counts are dollars and solid block counts are hundreds. Shift-click applies ten times the amount. Review the total and click **Request**.
3. The customer checks the seller and amount, then clicks **Confirm** or **Decline** in chat. For a request from Ramferius, type `/payment confirm Ramferius` or `/payment decline Ramferius`. Tab completion offers pending names. Old chat buttons cannot approve a replacement request. Any eligible nearby customer can accept without a pass or property key. Seller access is checked again before funds transfer.
4. The transfer moves whole dollars from the customer's ATM balance to the seller's. The seller must remain within six blocks of the terminal and the customer within the configured radius. Leaving range, disconnecting, removing the terminal or waiting 60 seconds cancels the request.

If a storage error occurs during a transfer, stop trading and check the server log. Preserve `transfer.yml` and the `transactions` folder. Fix storage and restart to recover pending operations.

## Guns and ammunition

All four guns are tagged unbreakable iron hoes. The pistol and carbine share regular cartridges. The Swift SMG takes compact rounds and the Ridge Marksman takes heavy rounds. The Swiss switchblade, combat knife and patrol baton use sword mechanics. By default, only marked melee weapons and fired Minetopia bullets can damage other players in a city. Disable **protection.weapon-only-pvp** to defer to the normal server rules. Use them in a registered city with world PvP enabled. Normal iron hoes, snowballs and iron nuggets keep their usual behavior.

| Default | Pistol | Carbine | Swift SMG | Ridge Marksman |
| --- | ---: | ---: | ---: | ---: |
| Damage points before modifiers | 5 | 7 | 3 | 10 |
| Magazine | 12 | 24 | 30 | 6 |
| Durability | 250 | 500 | 360 | 180 |
| Delay between shots | 450 ms | 300 ms | 160 ms | 950 ms |

Hold a carbine or marksman rifle and **sneak + punch** to toggle the pack reticle and zoom. Right-click shoots while scoped, even when sneaking. Toggle the scope off before reloading. The zoom uses temporary Slowness and depends on the client’s FOV effects setting. Changing slots or opening a menu exits the scope.

Right-click to fire. A hidden tagged snowball handles the hit. The displayed bullet follows its velocity, including pitch and drop. The shooter sees cyan Ammo and Durability labels with white values. Sneak and right-click with cartridges in your inventory to reload. A gun at zero durability stays in your hand. Sneak and right-click with a service kit to repair it. A fully loaded gun can also be serviced before reaching zero.

Power, capacity, maximum durability and item names are stamped on newly issued items. Delays, projectile speed and the enable switch are read during play. Changes from **Settings** save into `plugins/Minetopia/config.yml`. Restart after editing that file by hand.

## NPCs, suitcases and trash

The mayor wears a navy suit and the level clerk wears a teal uniform. They use local 64 × 64 skins on player-shaped display models with separate heads and persistent interaction targets. They do not appear in the online player list. Right-click or punch to open the service. They face the closest visible non-spectator by default.

Staff can open **NPC settings** using the comparator on either service screen. Rename the worker, switch uniforms, change the service or toggle following. Turning following off faces the NPC toward your current position. Change the default 10-block range in **Settings → Services → NPC look distance**. Keep display and interaction entities out of cleanup tools.

- **Level check** — Right-click or punch the NPC. Check the quoted cost and bank balance before clicking to claim one level. The bank charge and new level are saved together. Claimed levels persist when you spend money or your condition drops.
- **Mayor** — Right-click or punch to review your home city. Choose **Register here** to register in the NPC's city. The city staff role and the interactive NPC are separate.
- **Suitcase** — Hold the custom brown shulker box in the main hand and right-click. Click a stack to transfer it directly between inventories or right-click for one. The 27 slots are stored in the item. Close the menu and drop the case to pass all contents to the next holder. Nested shulker boxes and bundles are blocked. A lost, destroyed or discarded case takes its contents with it.
- **Trash can** — Right-click a dropper to open **Trash**. The single row contains nine empty slots. The old tiled disposal graphic and its setting have been retired. Click the upper tray with an item on your cursor or shift-click an inventory stack to delete it immediately. Deletion is permanent, including any contents of a discarded suitcase. This is a separate disposal interface. It does not expose the real dropper inventory or automatically erase incoming hopper items.

## Verification

Run `mvn clean package` with JDK 21 to rebuild and execute the tests. The JAR appears in `target`. The automated tests use mocked Bukkit events and temporary on-disk files. The shaded JAR includes Apache HttpClient and HttpCore for image downloads and TwelveMonkeys ImageIO for WebP.

To rebuild the overlay, use Node 24, FFmpeg with libvorbis and Python 3. Run **npm install --prefix pack --no-save pngjs@7**, **node pack/preview.mjs**, **node pack/garage-preview.mjs**, **node pack/hand-preview.mjs** and **python pack/package.py** in order from the project root. The optional vehicle import script accepts the original archive. Converted models are included. Preview images use a separate renderer.

### Multiplayer checks before rollout

- Assign an issuer, fill and sign a book, trade it and check the original with a second account. Try another draft after revoking the appointment.
- Open a public chest and a double chest at a plot edge. Test protected block placement and breaking. Check a dropper from several directions and in hand.
- Check Tab and the green upgrade count. Compare the bank before and after the first paid level. Rejoin to verify both values.

- Walk onto an existing iron teleporter with another player. Check the destination and facing, then create a station, restart, and repeat. Try a blocked landing and a station leading to another plate.
- Check every car from first person and F5 on level ground. Stop with the rear axle on a curb and the front on a lower road. Reverse, park, reload the chunk and re-enter.

- Join with no local overlay, accept the prompt and check the Level Check artwork. Rejoin with resource packs disabled and verify the disconnect.
- Trade between two accounts. Edit an offer after one confirmation, cancel with Escape, then complete a swap and a gift. Check the recipient inventory when full.
- Walk across a camera's view, leave the scene, restart and play the clip from its linked computer. Check full-screen and monitor playback. Verify another account cannot access the footage or see the replay figures.
- Test Shift, disconnect and server restart in full screen. Verify location, game mode and flight permissions after return. Check compatibility with other teleport and spectator restrictions before rollout.
- Buy a vending snack and check the bank balance, use the final water level in a cauldron twice, and compare the FBI boots equipped and unequipped.
- Try both plot directory links as a visitor and an owner. Check an expired payment button after a new request from the same player.

- Compare the bank pass, compact car, suitcase and cuffs in both hands. The included resting-hand projection uses a 70-degree camera. Check your own field of view, bobbing and shaders.
- Test the police permission with two accounts, a corner, steps, manual release and logout. Verify the escort ends without leaving blindness.
- Have two buyers inspect the same vacant plot, then confirm one sale. Check the owner, balance and access after restart. Try changing the price before confirming.
- Walk between snow, sand and a normal street. Change condition across both thresholds and check that boosts fall when condition drops.
- With a second player watching the Corvette, check that the driver stays behind the wheel at full throttle, braking and reversing. Verify both axles stop at rest and remain in their wheel arches through turns.
- Deposit a named item in the last slot of each trunk. Pack, trade, place and restart. Check that the new owner can retrieve the item just once.
- Test a WebP on a 40 × 4 wall that crosses chunks. Check each end after restart. Replace the image, then remove the board and reload the chunks.
- Compare car bodies and wheels with shaders on and off. Check the center of the cockpit, ignition, idle, driving, pitch and shutdown. Drive across a carpet, a lower slab and a one-block rise.
- Check every scoreboard icon, disposal tray, bullet direction and both workers. Test turning the workers toward different players. Change a uniform and freeze one worker before restarting.
- Fill a 3 × 2 wall with a public PNG. Walk away, return and restart without the source image online. Test replacement, a failed link and removal.

- Try a public trapdoor, a private trapdoor, a locked chest, personal inventory, the ATM and the terminal with your actual protection plugins.
- Break two public plants. Have staff place and remove a block in one spot. Only the untouched spot should regrow.
- Start with a customer balance of $100 and seller balance of $0. Decline a $25 request, then approve a fresh one. Verify $75 and $25 on both the ATM and pass after restarting.
- Cross the terminal radius and confirm the head disappears. Verify expired or previously clicked requests cannot charge again.
- Drink water twice and check the cooldown. Confirm the date, local temperature and city colors after changing worlds.
- Test the two gun models, reloading and zero durability in an enabled PvP world. Confirm your other region plugins still apply their intended PvP rules.
- Transfer a filled suitcase between players, relog and reopen it. Test trash disposal with expendable items.
- Spawn both NPCs, register a home, claim a level and confirm both workers and the claimed level survive a restart.
- Place each model and check seat height, heading and visibility from both cameras. Check steering, braking, reverse, a slab ramp, a wall and a private plot with and without a key.
- Fill a standard tank with 20 L, 10 L, 5 L and another 10 L. Expect 40 L in the car and 5 L left in the final can. Fit a tank and add the last 5 L. Check that removing the tank is blocked while over 40 L.
- Fit a spoiler and engine, drive between chunks, park, restart the test server and verify the fuel, upgrades and owner. Have a second player try to drive, then transfer the car by packing and handing it over.
