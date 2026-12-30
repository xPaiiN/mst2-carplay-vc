# mst2-carplay-vc

This patch brings CarPlay media information including title, artist, album, playback progress, shuffle status and cover art to the cluster instead of just showing the generic "Apple CarPlay" text. Telephony also shows up on cluster, with recently called list, call duration, battery state, mute and hold.

It also enables a "Share to External Maps" button within navigation apps to directly import the addresses into the internal Navi, a higher display resolution for more content on the main display (iOS 26+) and keeps CarPlay visible next to the front PDC view. The ambient light follows the color of the album cover and turns green during calls, the navigation map and car menu show the current song instead of just "USB" and the device list shows the real iPhone name.

Media info on cluster is turned on by default after install. Other features can be controlled in a custom settings menu in the Full-Link/Smartphone section of the HU.

Supports most HMI versions H29.xxx.xx with FW 04xx or higher (see [Compatibility](#compatibility)).

Compatible with Virtual Cockpit and non-VC clusters (ZR + PQ)

Works both on wired USB-cable and wireless connection via third-party dongles.

See [feature availability](#features) for every unit

For more information about the patch, see [wiki](https://github.com/xPaiiN/mst2-carplay-vc/wiki).

|                           Stock HU                           |
| :----------------------------------------------------------: |
| <img src="https://github.com/xPaiiN/mst2-carplay-vc/blob/main/pics/1.jpg" width="1240"> |

|                          Patched HU                          |
| :----------------------------------------------------------: |
| <img src="https://github.com/xPaiiN/mst2-carplay-vc/blob/main/pics/2.jpg" width="1240"> |

## Compatibility

> [!CAUTION]
>
> - Only supports MST2 TechniSat ZR/PQ (MIB2 STD)
> - Does NOT work with:
>   - MST2 Delphi (MIB2 STD)
>   - MHI2 Harman (MIB2 High)

### Supported head units

| HMI version | Firmware                                                     | Unit   | Brand           | Region     | v3.0 | v2.0 | v1   |
| ----------- | ------------------------------------------------------------ | ------ | --------------- | ---------- | ---- | ---- | ---- |
| H29.344.66  | 0516, 0515, 0514, 0512                                       | ZR     | Seat            | EU         | ✅    | ✅    | ✅    |
| H29.319.120 | 0480                                                         | ZR, PQ | Seat, Skoda, VW | EU         | ✅    | ✅    | ❌    |
| H29.319.93  | 0480, 0478, 0477, 0475, 0472, 0469, 0468                     | ZR, PQ | Seat, Skoda, VW | EU, NA, CN | ✅    | ✅    | ❌    |
| H29.319.85  | 0476  | ZR     | Skoda           | CN         | ℹ️  | ❌    | ❌    |
| H29.319.76  | 0605, 0480, 0478, 0475                                       | ZR, PQ | Seat, Skoda, VW | EU, NA     | ✅    | ✅    | ❌    |
| H29.319.58  | 0472                                                         | ZR     | VW              | EU         | ℹ️  | ❌    | ❌    |
| H28.28.x    | 0370, 0369, 0368, 0367, 0366, 0363, 0361, 0360, 0359, 0356, 0353, 0351, 0346 | ZR, PQ | Seat, Skoda, VW | EU, NA, CN | ❌    | ❌    | ❌    |
| H25.14.x    | 0604, 0388, 0255, 0254, 0253, 0252, 0249, 0248, 0247, 0245, 0241, 0240 | ZR, PQ | Seat, Skoda, VW | EU, NA, CN | ❌    | ❌    | ❌    |
| H24.x       | 0138, 0137, 0135                                             | ZR, PQ | Skoda, VW       | EU, RoW    | ❌    | ❌    | ❌    |

- ℹ️ Factory firmware, blocked by `Install` (E05). Update to a newer firmware first, e.g. 0478 or 0480
- HMI version counts, not firmware
  - The same firmware can come with different HMI versions
- RoW region isn't supported yet
- Older HMI versions (H28 and older) and unknown variants aren't supported
- Audi and VW with MST2 Delphi or MHI2 Harman units aren't supported
- Only H29.344.66 (ZR, EU) is tested in a car, install others at your own risk

> [!IMPORTANT]
>
> Partly vibecoded project. Not responsible for any damages. Use at your own risk. More in the [disclaimer](#license-and-disclaimer) section at the bottom.

## Features

| Feature | ZR | PQ | Region | Default | Additional info |
| --- | :---: | :---: | --- | :---: | --- |
| Media info | ✅ | ✅ | all | on | title, artist and album |
| Cover | ✅ | ❌ | all | on | PQ: small cluster has no field for cover |
| Playback progress | ✅ | ❌ | all | on | uses the 4th text line, PQ only has 3 |
| Shuffle status | ✅ | ❌ | all | on | not available for PQ yet |
| Share to External Maps | ✅ | ✅ | EU, NA | on | only with factory navigation |
| Telephony | ❓ | ❌ | all | off | see below |
| Ambient light | ✅ | ❌ | all | off | only if multicolor ambient light is installed |
| Media info on main screen | ❓ | ❓ | some | off | see below |
| Real phone name | ✅ | ✅ | all | off | in the Full-Link device list |
| Display resolution | ✅ | ✅ | all | off | iOS 26+, 110 to 125 % |
| Front PDC view | ✅ | ❌ | all | off | needs front parking sensors. not available for PQ yet |

- ❓ depends on your unit, `Install` checks it automatically
  - Telephony: needs the same CarPlay driver as my unit (H29.344.66 EU). `Status` shows `phone support: yes` or `no`
  - Media info on main screen: only supports these units
    - ZR+PQ: H29.319.120 (EU)
    - ZR: H29.344.66 (EU)
    - PQ: H29.319.93 (NA, CN)
- Features can be switched on or off in the new custom [settings menu](#settings-menu)
- Both menu and `Status` in GEM show available features
- The menu runs on all supported units

### Media info

- Takes about 1 - 2 seconds to appear on the cluster
- Can be any media source, as long as it's displayed as a song
- No animations for fading songs

More details in wiki: [Song Data](https://github.com/xPaiiN/mst2-carplay-vc/wiki/Song-Data)

### Cover

- Takes about 3 - 6 seconds to appear on the cluster
- The cover doesn't change if the next song has the exact same cover, e.g. for albums
- Displays the default blank cover for songs without a cover

More details in wiki: [Cover Art](https://github.com/xPaiiN/mst2-carplay-vc/wiki/Cover-Art)

### Playback progress

- Updates every second, elapsed and remaining time always change together
- Shows how much time has elapsed and how much is still left
- Uses the fourth row, which is normally empty and only used for longer song titles
- Normal length tracks look like this: `1:05 .....|............ -2:15`
- Live sets or tracks over an hour look like this: `0:12:30 .|.......... -1:07:30`

More details in wiki: [The progress line](https://github.com/xPaiiN/mst2-carplay-vc/wiki/Song-Data#the-progress-line)

### Shuffle status

- Takes about 2 - 3 seconds to appear on the cluster
- Mirrors the shuffle status from media apps

More details in wiki: [Song Data](https://github.com/xPaiiN/mst2-carplay-vc/wiki/Song-Data#writing-to-the-cluster-mqb-stack)

### Navigation

- In CarPlay map apps (only Apple Maps supports it afaik) it enables a button that sends the address or destination to the internal HU navi
- This is a one-time hand-off of the destination from CarPlay to the HU, not true turn by turn
- A warning in CarPlay might appear if you cancel the route on the HU
  - `"Unable to Send: Timed out waiting for the connected car to respond."`
  - This is harmless and can be safely ignored

|                   "Share to External Maps"                   |             Address imported into internal Navi              |
| :----------------------------------------------------------: | :----------------------------------------------------------: |
| <img src="https://github.com/xPaiiN/mst2-carplay-vc/blob/main/pics/3.jpg" width="620"> | <img src="https://github.com/xPaiiN/mst2-carplay-vc/blob/main/pics/4.jpg" width="620"> |

More details in wiki: [Share to External Maps](https://github.com/xPaiiN/mst2-carplay-vc/wiki/Share-to-External-Maps)

### Telephony

- Same features as a Bluetooth phone (except caller picture, phone book and favorites)
- In the telephony menu on cluster:
  - Recently called list (up to 12)
    - Numbers callable from the cluster
    - Calls to the same number are combined, with the number of calls and the time behind the name, e.g. `Name (2) - 14:05 / 24.12.`
    - Time and date are always in the German format (24 h, day.month) for now. If you need another one, leave feedback and I will add it in the next update
  - Battery state
  - Native CarPlay icon in front of the "Apple CarPlay" device name
- While calling:
  - Call duration behind the caller name, e.g. `Name 1:23`
    - Cluster has its own call duration field for it, but it can't be replaced yet
  - Mute and hold buttons available

| <img src="https://github.com/xPaiiN/mst2-carplay-vc/blob/main/pics/11.jpg" width="400"> |
| :----------------------------------------------------------: |

More details in wiki: [Telephony](https://github.com/xPaiiN/mst2-carplay-vc/wiki/Telephony)

### Settings menu

- A custom settings page replaces the stock Full-Link/Smartphone config menu
- Media info in the cluster and all new features can be turned on or off
- In German and English, follows the language of the HU
- Features and pages:
  - CarPlay settings: Instrument cluster, Main display, Ambient light, Manage settings
  - System & Information: version, available features, HMI and FW version, unit type
  - Diagnostics: `Debug Mode` and `Collect logs`
  - Restore defaults sets all features to default 
- `Install`, `Update` and `Uninstall` only in GEM

|                          Start page                          |                         Main display                         |
| :----------------------------------------------------------: | :----------------------------------------------------------: |
| <img src="https://github.com/xPaiiN/mst2-carplay-vc/blob/main/pics/30.jpg" width="400"> | <img src="https://github.com/xPaiiN/mst2-carplay-vc/blob/main/pics/36.jpg" width="400"> |

More details in wiki: [Settings Menu](https://github.com/xPaiiN/mst2-carplay-vc/wiki/Settings-Menu)

### Translations

- Only English and German supported for now
- Translate the provided table, fill in your language and upload it as [issue](https://github.com/xPaiiN/mst2-carplay-vc/issues) or pull request

More details in wiki: [Translating](https://github.com/xPaiiN/mst2-carplay-vc/wiki/Translating)

### Media info on main screen

- The media info box of the navigation map and the car menu on the main screen
- Shows artist, album and title instead of just the generic "USB"

| <img src="https://github.com/xPaiiN/mst2-carplay-vc/blob/main/pics/12.jpg" width="400"> |
| :----------------------------------------------------------: |

More details in wiki: [Media info on main screen](https://github.com/xPaiiN/mst2-carplay-vc/wiki/Main-Display#media-info-on-main-screen)

### Real phone name in Full-Link/Smartphone menu

- The Full Link device list shows the real name of your iPhone instead of "iPhone"
- With 2 or more iPhones every entry keeps the name of its own phone, so you can tell them apart
- iPhone needs to be connected once

| <img src="https://github.com/xPaiiN/mst2-carplay-vc/blob/main/pics/13.jpg" width="400"> |
| :----------------------------------------------------------: |

More details in wiki: [Phone names](https://github.com/xPaiiN/mst2-carplay-vc/wiki/Main-Display#phone-names)

### Ambient light

- The ambient light follows the most dominant color of the current album cover
- Green color during calls
- Color transition to the next color takes about 1 second
- Previously set ambient light color is saved
- Custom ambient light color can be saved from any current cover

| <img src="https://github.com/xPaiiN/mst2-carplay-vc/blob/main/pics/31.jpg" width="400"> |
| :----------------------------------------------------------: |

More details in wiki: [Ambient Light](https://github.com/xPaiiN/mst2-carplay-vc/wiki/Ambient-Light)

### Display resolution (iOS 26+)

- Scales main screen smaller so more elements are visible
- Only for iOS 26+

| Step          | Display resolution | Smart Display Zoom (iOS 26+) |
| ------------- | ------------------ | ---------------------------- |
| 100 % (stock) | 800×480            | 924×554                      |
| 110 %         | 880×528            | 1014×608                     |
| 115 %         | 920×552            | 1062×638                     |
| 120 %         | 960×576            | 1110×666                     |
| 125 %         | 1000×600           | 1736×1042                    |

Smart Display Zoom is measured with screenshots on the iPhone.

|                    iOS 18, 100 % (stock)                     |                    iOS 26, 100 % (stock)                     |
| :----------------------------------------------------------: | :----------------------------------------------------------: |
| <img src="https://github.com/xPaiiN/mst2-carplay-vc/blob/main/pics/15.jpg" width="400"> | <img src="https://github.com/xPaiiN/mst2-carplay-vc/blob/main/pics/16.jpg" width="400"> |

|                        iOS 26, 110 %                         |                        iOS 26, 115 %                         |
| :----------------------------------------------------------: | :----------------------------------------------------------: |
| <img src="https://github.com/xPaiiN/mst2-carplay-vc/blob/main/pics/17.jpg" width="400"> | <img src="https://github.com/xPaiiN/mst2-carplay-vc/blob/main/pics/18.jpg" width="400"> |

|                      Now Playing, 100 %                      |                      Now Playing, 115 %                      |
| :----------------------------------------------------------: | :----------------------------------------------------------: |
| <img src="https://github.com/xPaiiN/mst2-carplay-vc/blob/main/pics/19.jpg" width="400"> | <img src="https://github.com/xPaiiN/mst2-carplay-vc/blob/main/pics/20.jpg" width="400"> |

More details in wiki: [Display scaling](https://github.com/xPaiiN/mst2-carplay-vc/wiki/Main-Display#display-scaling)

### Front PDC view not blocking CarPlay with blackscreen

- CarPlay stays visible next to the small front PDC view window
- Blackscreen that is layered over active CarPlay screen is hidden
- Sensors, rear camera and the RVC PDC screen are not modified

| <img src="https://github.com/xPaiiN/mst2-carplay-vc/blob/main/pics/21.jpg" width="400"> |
| :----------------------------------------------------------: |

More details in wiki: [Front PDC view](https://github.com/xPaiiN/mst2-carplay-vc/wiki/Main-Display#front-pdc-view)

## Requirements

- [Compatible head unit](#compatibility)
- Developer Mode / Green Engineering Menu activated
- [MIB STD2 Toolbox](https://github.com/olli991/mib-std2-pq-zr-toolbox) installed on your HU
- [MIB STD2 Toolbox](https://github.com/olli991/mib-std2-pq-zr-toolbox) files on your sd-card
- SD-card formatted to FAT32, cluster size 4096 bytes
- `Activate permanent telnet and console access` enabled once in GEM under /mibstd2-toolbox/network
  - In case of emergency or anything going wrong

> [!NOTE]
>
> *Optional, only for manual [telnet method](#install-via-telnet):*
>
> - D-Link DUB-100 Ver.D1 Ethernet to USB adapter, or a compatible converted adapter
> - Laptop

## How to install

### Prepare the sd-card

Download `mst2-carplay-vc-v3.0.zip` from the [latest release](https://github.com/xPaiiN/mst2-carplay-vc/releases/latest), extract it and copy `custom/` to the sd-card along with the toolbox files. If there are still files of an older version in `custom/greenmenu/` or `custom/java/`, delete them first.

**The sd-card should look like this (only showing required files for the patch):**

```text
sd/
└── custom/
    ├── cpvc-package.txt
    ├── cpvc/
    │   ├── cpvc-bridge-base.jar
    │   ├── cpvc-bridge-cn.jar
    │   ├── cpvc-bridge-eu.jar
    │   ├── cpvc-bridge-na.jar
    │   ├── cpvc-cover-elf
    │   ├── cpvc-hook-ipod-mm
    │   └── cpvc-tel-lib.so
    ├── greenmenu/
    │   ├── mibstd2-carplay-vc.esd
    │   └── scripts/
    │       ├── cpvc_apply.sh
    │       ├── cpvc_check.sh
    │       ├── cpvc_install.sh
    │       ├── cpvc_install_debug.sh
    │       ├── cpvc_lib.sh
    │       ├── cpvc_logs.sh
    │       ├── cpvc_state.sh
    │       ├── cpvc_uninstall.sh
    │       └── cpvc_update.sh
    └── java/
        ├── cpvc-bridge.jar   (empty on purpose, stops the old v2.0 menu)
        └── DO NOT REMOVE THIS
```

> [!IMPORTANT]
> **Check battery voltage in GEM**
> 
> Above 12.0 V is ok, below 12.0 V warns and below 11.6 V is critical.
>
> With a weak battery the HU can shut down by itself, possibly in the middle of an install, update or uninstall.
>
> Start the engine or connect the battery to a charger

> [!IMPORTANT]
> If you get an error, do NOT reboot instantly if anything was changed. Look up [Error codes](#error-codes) for what to do.

> [!TIP]
>
> - To reboot the HU, hold the power/volume knob for about 12 seconds, until you see the boot logo again
> - With 2 sd-cards inserted, the slots often swap places after a HU reboot:
>   - sd-slot 1 becomes `/media/mp001` and sd-slot 2 becomes `/media/mp000`
> - Always copy the complete `custom/`. There is one `cpvc-bridge-….jar` per region, the script checks that all of them are there and only installs the right one for your unit
> - No sd-card is needed for `Status` and `Uninstall`
>   - `Install`, `Update` and `Collect Logs` need the sd-card with `custom/`
> - The scripts back up the original `runHMI.sh` and `iap2.cfg`, and `mm-ipod` if telephony is supported
>   - HU:
>     - `/tsd/hmi/runHMI.sh.bak` 
>     - `/tsd/var/sal/carplay/iap2.cfg.bak`
>     - `/usr/sbin/mm-ipod.orig`
>   - SD:
>     - `backup/carplay-vc/runHMI.sh`
>     - `backup/carplay-vc/iap2.cfg`
>     - `backup/carplay-vc/mm-ipod`
>   - `Uninstall` uses the backup on the HU first, the sd-card only if that one is missing (not for `iap2.cfg`)

### Install via GEM (recommended)

- Insert the prepared sd-card in any slot
- Open GEM
- browse to /mibstd2-toolbox/customization/greenmenu
- `Copy custom Green Engineering Menu screens and scripts to unit`
- Close and re-open GEM when done
- browse to /mibstd2-toolbox/customization/carplay-vc
- `Install`
- Reboot if everything ok
- Enjoy :)
- Feel free to share your results in this [discussion](https://github.com/xPaiiN/mst2-carplay-vc/discussions/1) <3

### Install via telnet

Requires the optional parts listed under [Requirements](#requirements).

Set this network config on your laptop's network interface:

| Network            | Value                    |
| ------------------ | ------------------------ |
| IPv4 address       | `192.168.1.10`           |
| Subnet mask        | `255.255.255.0` or `/24` |
| Gateway (optional) | `192.168.1.4`            |

- Plug the USB to LAN adapter in any USB slot of the HU
- Connect with any telnet client (e.g. PuTTY, MobaXterm or Terminal):

| Telnet | Value         |
| ------ | ------------- |
| Host   | `192.168.1.4` |
| Port   | `23`          |

- Login:
  - user `root`
  - password `root`
- Locate the sd-card path
  - sd-slot 1 is `/media/mp000`
  - sd-slot 2 is `/media/mp001`
  - Replace the `?` with your actual sd-slot
    - You can also just execute the script with `?` as the slot
- Run the install script:

```sh
sh /media/mp00?/custom/greenmenu/scripts/cpvc_install.sh
```

- Reboot if everything ok
- Enjoy :)
- Feel free to share your results in this [discussion](https://github.com/xPaiiN/mst2-carplay-vc/discussions/1) <3

## How to uninstall

> [!NOTE]
>
> - HU will be restored back to stock state
>   - `runHMI.sh`, `iap2.cfg` and `mm-ipod` restored from backups and patch files removed
>   - all settings will be removed
> - The menu will not be removed from GEM
>   - To remove it too, run `Restore Green Engineering Menu from backup` in GEM under /mibstd2-toolbox/customization/greenmenu and reboot

### Uninstall via GEM

- Open GEM
- browse to /mibstd2-toolbox/customization/carplay-vc
- `Uninstall`
- Reboot if everything ok

### Uninstall via telnet

Connect like in [Install via telnet](#install-via-telnet), then run this uninstall script:

```sh
sh /media/mp00?/custom/greenmenu/scripts/cpvc_uninstall.sh
```

## How to troubleshoot

Only needed for reproducing issues (for errors, look up [Error codes](#error-codes)).

- Open GEM
- browse to /mibstd2-toolbox/customization/carplay-vc
- `Install (debug, only if asked)`
  - on an already patched unit, this just turns the debug logs on
  - or turn on `Debug Mode` in the settings menu under Diagnostics, applies after a few seconds
- Reboot if everything ok
- Reproduce the error
- `Collect Logs` in GEM or in the settings menu, writes a log folder to the sd-card: `cpvc-logs-3.0-<date>`

> [!WARNING]
> The collected logs contain sensitive data like VIN, serial numbers, location, phone names, your contacts and call list and the hotspot password. Clean them with [cpvc_clean_logs.py](https://github.com/xPaiiN/mst2-carplay-vc/blob/main/tools/cpvc_clean_logs.py) before you create an issue and attach them.
>
> Always use the script of the newest version. From v3.0 on it also removes contacts, the call list, paired phones, hotspot names and Wi-Fi keys.
>
> More details for debugging in the [wiki](https://github.com/xPaiiN/mst2-carplay-vc/wiki/Debugging).

## Updating to a newer version

| Installed | How to get to the newest version |
| --- | --- |
| v3.0 or newer | Directly with the update button, you can skip versions in between |
| v2.0 | Replace GEM menu with v3, `Uninstall`, reboot, `Install`, see [Updating from v2.0](#updating-from-v20). Also works directly with a version newer than v3.0 |
| v1 | Remove patch **and** menu first, see [Updating from v1](#updating-from-v1) |

- Copy `custom/` of the new version to the sd-card
- Insert the sd-card in any slot
- Open GEM
- browse to /mibstd2-toolbox/customization/carplay-vc
- `Update - Step 1 - Verify`, it checks the sd-card and confirms update for `Step 2`
- `Update - Step 2 - Execute`
- Reboot if everything ok
- Enjoy :)
- Feel free to share your results in this [discussion](https://github.com/xPaiiN/mst2-carplay-vc/discussions/1) <3

More details in wiki: [Updating](https://github.com/xPaiiN/mst2-carplay-vc/wiki/Updating)

## Updating from v2.0

Needed one last time. Unlike v1, you dont have to restore GEM menu, the new files just replace the old ones:

- Delete the v2.0 files in `custom/greenmenu/` and `custom/java/` from the sd-card and copy `custom/` of v3.0
- Insert the sd-card in any slot
- Open GEM
- browse to /mibstd2-toolbox/customization/greenmenu
- `Copy custom Green Engineering Menu screens and scripts to unit`
- Close and re-open GEM when done
- browse to /mibstd2-toolbox/customization/carplay-vc
  - `Status` should show `installed: yes, v2.0`
- `Uninstall`
- Reboot if everything ok
- Open GEM again and `Install`
- Reboot if everything ok

## Updating from v1

Different from v2.0: v1 has to be removed completely with its own menu first, and the GEM menu has to be restored too. If v1 is still installed but its menu is gone, download the v1 zip for your variant from [v1.0.0 (legacy) release](https://github.com/xPaiiN/mst2-carplay-vc/releases/tag/v1.0.0), copy its `custom/` to the sd-card. Then remove it like this:

- Insert the sd-card in any slot
- Open GEM
- browse to /mibstd2-toolbox/customization/greenmenu
- `Copy custom Green Engineering Menu screens and scripts to unit`
- Close and re-open GEM when done
- browse to /mibstd2-toolbox/customization/carplay-vc (v1 menu)
- `Disable + Cleanup`
- Reboot
- Open GEM again
- browse to /mibstd2-toolbox/customization/greenmenu
- `Restore Green Engineering Menu from backup`
- Reboot
- Put the sd-card back into your PC and delete all v1 files from the sd-card:

```text
sd/
├── custom/
│   ├── greenmenu/
│   │   ├── carplay-vc.esd
│   │   └── scripts/
│   │       ├── cpvc_activate.sh
│   │       ├── cpvc_activate_debug.sh
│   │       ├── cpvc_common.sh
│   │       ├── cpvc_copy_logs.sh
│   │       ├── cpvc_deactivate.sh
│   │       └── cpvc_status.sh
│   └── java/
│       ├── cpvc-cover-bridge
│       └── mst2-carplay-vc-<variant>-v1.jar
└── method2-console/   (only if optional method used)
```

- Then continue with normal installation of v3.0

## Error codes

Every error has a code and says if anything was changed. If it says one of these, the HU is fine and it is safe to reboot:

- `No changes were made`
- `All changes were undone`
- `The unit was not changed`

Only exception is E01: `runHMI.sh` was already damaged before, so do NOT reboot.

> [!CAUTION]
>
> - `Undo incomplete, the unit is partly patched`: Do NOT reboot
>   - Run `Uninstall` first
>   - If it could not be restored with the scripts, restore it manually via telnet from the backups before you reboot
> - A damaged `runHMI.sh` (E01, E24, D08) is more critical than a broken `iap2.cfg`
>   - A broken `iap2.cfg` only affects CarPlay, a broken `runHMI.sh` softbricks your HU
> - As long as you follow everything correctly, there should be no problems.

**Install errors**

| Code          | Message                                        | What to do                                                   |
| ------------- | ---------------------------------------------- | ------------------------------------------------------------ |
| E01           | runHMI.sh is missing or damaged                | Do NOT reboot. Run `Uninstall` or manually restore the file from your backup |
| E02           | this unit is not supported                     | The unit variant is unknown. Open an issue and attach `sd/custom/report/` |
| E05           | this firmware is not supported yet             | H29.319.58 and H29.319.85: update the firmware first, see [Supported head units](#supported-head-units). Otherwise open an issue and attach `sd/custom/report/` |
| E06           | no SD card found                               | Insert the SD-card with the patch and try again              |
| E07           | the package on the SD card is incomplete       | Copy `custom/` from the zip again. With a v3.0 sd-card and the v2.0 menu: copy the menu to the unit first |
| E08           | mst2-carplay-vc v1 is installed                | Remove v1 completely first, see [Updating from v1](#updating-from-v1) |
| E09           | an older patch is installed                    | Remove it with its own menu first                            |
| E10           | iap2.cfg is not original                       | The file has an unexpected format, another patch may have replaced it. Open an issue and attach logs |
| E11           | v3.0 is already installed                      | `Update - Step 1 - Verify`, then `Update - Step 2 - Execute` |
| E11           | old install found                              | v2.0 or a partial install: `Uninstall`, reboot, `Install`    |
| E11           | an update was interrupted                      | `Uninstall`, reboot, `Install`                               |
| E12, E14, E26 | cannot write to the unit                       | Reboot and try again                                         |
| E13           | cannot clean up an old install                 | Reboot and try again                                         |
| E15           | iap2.cfg could not be prepared                 | Reboot and try again                                         |
| E16           | iap2.cfg does not exist yet                    | CarPlay never ran. Connect it once, then install             |
| E17, E18      | backup of runHMI.sh / iap2.cfg failed          | Check that the unit storage isn't full                       |
| E19, E21      | iap2.cfg could not be patched / check failed   | Open an issue and attach logs                                |
| E20           | iap2.cfg could not be written                  | Storage may be full or read-only                             |
| E22, E23      | copy failed (cpvc-bridge.jar / cpvc-cover-elf) | Copy `custom/` again, then check that the unit storage isn't full |
| E24           | runHMI.sh could not be patched                 | Do NOT reboot. Check if runHMI.sh is valid before trying again. |
| E25           | menu could not be installed                    | Reboot and run `Install` again. If it fails again, open an issue with logs |
| E27           | the package does not match this menu           | Copy the menu files of that package to the unit first        |
| E27           | the menu files do not belong together          | Copy the menu files to the unit again                        |
| E28           | phone support could not be installed           | Reboot and try again. If it fails again, open an issue with logs |

**Update errors**

| Code | Message                                         | What to do                                                   |
| ---- | ----------------------------------------------- | ------------------------------------------------------------ |
| U01  | no SD card found                                | Insert the sd-card with the new version                      |
| U02  | the package on the SD card is incomplete        | Copy `custom/` from the zip again                            |
| U03  | the patch is not installed                      | `Install` patch                                               |
| U04  | another or older patch is installed             | Remove it with its own menu first                            |
| U05  | the SD card has an older version                | See [Updating to a newer version](#updating-to-a-newer-version) |
| U07  | this package does not support your firmware     | Your installed version keeps working                         |
| U10  | copy failed                                     | Nothing was changed. Check the sd-card and try again         |
| U11  | switching to the new version failed             | The version from before was restored. Try again              |
| U12  | the last update was interrupted                 | `Update - Step 2 - Execute` undoes it, or `Uninstall`      |
| U12  | undo incomplete                                 | Do NOT reboot. Run `Uninstall` first                         |
| U13  | the installed version needs a new install once  | `Uninstall`, reboot, `Install`                               |
| U14  | the installed version is not complete           | `Uninstall`, reboot, `Install`                               |
| U15  | this SD card is not verified yet                | `Update - Step 1 - Verify` first                          |
| U15  | the result could not be noted                   | Reboot and verify again                                      |

**Uninstall errors**

| Code     | Message                                        | What to do                                                   |
| -------- | ---------------------------------------------- | ------------------------------------------------------------ |
| D01      | an older patch is installed                    | Remove it with its own menu first                            |
| D02      | mst2-carplay-vc v1 is installed                | Remove v1 completely first, see [Updating from v1](#updating-from-v1) |
| D04      | no valid backups found                         | Restore the files from `backup/carplay-vc/` on the SD-card manually via telnet |
| D05      | iap2.cfg state unknown                         | Open an issue and attach logs                                |
| D06, D07 | cannot write to the unit                       | Reboot and try again                                         |
| D08, D09 | runHMI.sh / iap2.cfg could not be restored     | Do NOT reboot. Run `Uninstall` or manually restore the file from your backup. Then run `Collect Logs` |
| D10, D11 | patch files / state files could not be removed | Run `Uninstall` again                                        |
| D12      | mm-ipod could not be restored                  | Run `Uninstall` again with the sd-card inserted              |

**Collect Logs errors**

| Code | Message                     | What to do                                   |
| ---- | --------------------------- | -------------------------------------------- |
| L01  | no SD card found            | Insert the SD-card with the patch            |
| L02  | cannot write to the SD card | Check that the card isn't full or locked     |
| L03  | logs incomplete             | The folder is still usable, attach it anyway |

## Successfully tested with

MST2:

- HU: MST2 TechniSat ZR
- Part Number: 5F0 035 877 (not patchable with SD-card method, only USB2HSD or eMMC)
- Region: EU
- Firmware: 0516
- HMI version: H29.344.66
- HW Version: H50x
- Seat Leon 5F

Cluster Virtual Cockpit:

- Part Number 5F0 920 790 A
- Software Version: 1701

Devices:

- iPhone 14 Pro iOS 27.0.1 (main)
- iPhone 15 Pro iOS 27.0.1
- iPhone 11 Pro iOS 16.6.1

Music sources:

- Apple Music
- Spotify
- YouTube sideloaded
- Local audio files (via iOS Files app)

Wireless adapter:

- Carlinkit 5.0
- Carlinkit 3.0

---

Shoutout to [@omonob](https://github.com/omonob) for helping out and testing cn-region on v1 <3

MST2:

- HU: MST2 TechniSat PQ
- Part Number: 5C0 035 682 G
- Region: CN
- Firmware: 0478
- HW Version: H32

MHI2.5:

- HU: MHI2 Harman
- Part Number: 3EB 035 048
- Region: CN
- Firmware: 0841
- HW Version: H55
  - Note: MHI2 version is in the works.

---

![](https://view-counter.tobyhagan.com/?user={xPaiiN}/{mst2-carplay-vc})

## Development

How the patch works and what it changes is in the [wiki](https://github.com/xPaiiN/mst2-carplay-vc/wiki).

### Stuff

I originally made this patch because it annoyed me that there was no stock implementation. I also wanted to see how far I could push AI without writing a single LOC myself.

Originally I started the research by myself and only used AI to write the bridge and stuff. From there progress evolved pretty quickly. I rewrote chunks of the scripts and some parts of the cover art logic for v2.0.0.

Softbricked the HU ~~twice~~ three times along the way. First from messing with `cpu.conf`, second time from an empty `runHMI.sh` on reboot, and third because `cpu.conf` pointed to files that did not exist, so HMI could not boot at all.

It turned into a bit more iterations than I expected. Somewhere around ~~300~~ 500 patch builds and about ~~120~~ 250 trips to the car to test them, since there is no safe way to work on these units and every test means copying it over, rebooting and checking. And I dont have a test bench unit.

Also I wrote this readme by myself tho, no AI used

### To-Do (internally, not implemented)

- [x] update button that installs the newest version
- [x] pq: confirm media info is working
- [ ] pq: confirm share to external maps is working
- [ ] older hmi sw h28 (fw 03xx) support
- [ ] row support
- [ ] delphi support
- [x] media integration
  - [x] title, artist, album
    - [x] changing within 0-1 seconds
    - [x] fix that songtext doesnt get cleared sometimes
  - [x] cover art
    - [x] changing within 3-6 seconds
    - [ ] cover art fixes: even more faster and stable
    - [x] no blank cover in between song switches
    - [x] cover stays if next or previous song has same cover (for album listens)
    - [x] fix that covers get stuck indefinitely rarely
    - [x] fix that songtext gets empty after 120 seconds but covers stay, while calling
  - [x] display shuffle icon if on (no interest in repeat icon as I don't use this ever and it also collides with shuffle on my hu)
  - [x] replace old "1:05 / 3:20" progress bar with a more realistic progress bar "1:05 .....|............ -2:15"
  - [x] ambientelight from dominant cover art color
- [x] telephony integration
  - [x] recents list
    - [x] date and time stamps
    - [x] callable from vc with buttons
  - [ ] ~~favorite list~~ not possible
  - [x] call duration (not possible natively, only as text behind caller name)
  - [x] mute
    - [x] fix mute state on vc persists through hang up to next call
  - [x] hold
  - [ ] ~~caller picture~~ not possible
  - [x] battery state
  - [x] native carplay icon before "Apple CarPlay" placeholder text
    - [ ] could be replaced with own phone name, but only without native carplay icon
  - [x] ~~removed~~ re-implemented call bypass implementation ~~from main patch as it really serves no purpose right now~~
- [x] custom carplay config menu replacing fulllink config menu
- [x] resync library to keep the ack numbers between hu and iphone in order
  - [x] avoids random crashes successfully, more stable than stock without patch
- [x] display scaling / resolution (requires iOS 26+)
- [x] front pdc view not blocking carplay with full blackscreen
- [x] true turn by turn route guidance with apple style lane guidance and side streets
- [x] media info instead of "USB" on hu screen
- [x] real phone names instead of placeholder "iPhone" device name
- [x] volume number in the volume popup (for seat leon specifically)
- [x] dolby atmos spatial audio for carplay
  - [x] for 2 channel can amp to 5.1 matrix
  - [ ] fixes for 5.1 for most amp and no external amp
- [x] navi implementation
  - [x] true turn by turn
  - [x] route guidance
  - [x] eta
  - [x] lane guidance
  - [x] sidestreets
  - [ ] highway fixes
  - [ ] more support for other countries than germany
    - [ ] localization
  - [ ] route to internal maps via most? (or bap?)
- [ ] mhi2 support (no eta yet for release)
- [x] fix that scripts sometimes freeze
- [x] fix that scripts wont accept jars
- [x] fix that scripts chose the wrong region
- [x] cleanup scripts
- [x] make scripts delete /tsd/var/carplayvc after uninstalling

### Sources

- [olli991/mib-std2-pq-zr-toolbox](https://github.com/olli991/mib-std2-pq-zr-toolbox)
  - scripts to dump mst2 filesystem
  - java patch architecture and script implementation
  - custom GEM menu entry
  - console access
  - +much more
- [adi961/mib2-android-auto-vc](https://github.com/adi961/mib2-android-auto-vc)
  - bridge architecture
- [luka-dev/mib2q-carplay-rgi](https://github.com/luka-dev/mib2q-carplay-rgi)
  - java build toolchain `zulu8.78.0.19-ca-jdk8.0.412` with `jclFoundation11.jar` and `j9jce.jar` bootclasspath stubs
  - build pattern: `javac -source 1.4 -target 1.4 -bootclasspath jclFoundation11.jar`
- [luka-dev/jxe2jar](https://github.com/luka-dev/jxe2jar)
  - for converting MIBHMI.jxe to .jar
- [Mr-MIBonk/M.I.B._More-Incredible-Bash (discussion #93)](https://github.com/Mr-MIBonk/M.I.B._More-Incredible-Bash/discussions/93)
  - for confirming the NavActiveIgnore patch approach
- [grajen3/mib2-lsd-patching](https://github.com/grajen3/mib2-lsd-patching)
  - MHI2 research
- [drive2.ru write-up](https://www.drive2.ru/l/647383926293153054/)
  - for MIBHMI.jxe patch approach through tsd.mibstd2.hmi.ifs

## License and disclaimer

The [MIT license](https://github.com/xPaiiN/mst2-carplay-vc/blob/main/LICENSE) applies only to this project's original code. The `de.vw.*` classes derived from stock code stay with their respective rights holders.

- This is a free hobby project. Nothing in this repository is sold, and I don't own or claim any rights to the stock software, names or logos it works with
- Not affiliated with, endorsed or supported by Volkswagen AG or its brands (SEAT, CUPRA, Skoda, Audi, Volkswagen), TechniSat, Apple or Google. All product names and trademarks belong to their owners and are only used to describe what the patch works with
- Everything here is provided "as is", without any warranty. You change your own car at your own risk, I'm not liable for any damage, data loss or warranty issues
- Don't use the menus or the console while driving

## More

Planned features which are not implemented in this repo yet. More research is needed before they run on other units (PQ and more HMI versions). No ETA yet. More info in the [wiki](https://github.com/xPaiiN/mst2-carplay-vc/wiki/What-Comes-Next).

### True turn by turn

- Turn by turn from CarPlay navigation right in the stock cluster fields, no map needed
- Turn arrow, bar, distance, the street you are on and the one you turn into, arrival time and distance to the destination
- Uses the same cluster functions as the factory navi, just with the data from CarPlay
  - Planned for PQ: without factory navi it goes into the media view, with factory navi it goes into the cluster like the factory navi

#### Lanes, Apple style

- Every lane gets its real info from CarPlay
- The lanes to take are filled, the others half filled, just like Apple Maps shows them
- The stock lane symbols only know an `X` for every lane you should not take

|               Stock lane symbols (early build)               |                     CarPlay lane symbols                     |
| :----------------------------------------------------------: | :----------------------------------------------------------: |
| <img src="https://github.com/xPaiiN/mst2-carplay-vc/blob/main/pics/5.jpg" width="400"> | <img src="https://github.com/xPaiiN/mst2-carplay-vc/blob/main/pics/6.jpg" width="400"> |

#### Side streets

- Turn arrow also shows the side streets of the junction
- The info comes from the junction data CarPlay sends and gets converted

|                           CarPlay                            |                           Cluster                            |
| :----------------------------------------------------------: | :----------------------------------------------------------: |
| <img src="https://github.com/xPaiiN/mst2-carplay-vc/blob/main/pics/7.jpg" width="400"> | <img src="https://github.com/xPaiiN/mst2-carplay-vc/blob/main/pics/8.jpg" width="400"> |

|                           CarPlay                            |                           Cluster                            |
| :----------------------------------------------------------: | :----------------------------------------------------------: |
| <img src="https://github.com/xPaiiN/mst2-carplay-vc/blob/main/pics/9.jpg" width="400"> | <img src="https://github.com/xPaiiN/mst2-carplay-vc/blob/main/pics/10.jpg" width="400"> |

### Volume numbers

- The volume popup on the head unit shows the volume as a number (0 to 30) right next to the bar
- The stock Seat popup only has the bar
- Can be switched off in the settings menu

| <img src="https://github.com/xPaiiN/mst2-carplay-vc/blob/main/pics/14.jpg" width="400"> |
| :----------------------------------------------------------: |

### Resync library

- A small additional library which stops the spamming of location packets from HU to iPhone
- Keeps the packet numbers (ACK) between HU and iPhone in order
- The stock USB driver sometimes sends an older number than before. Then the iPhone keeps resetting and the connection crashes
- This is a fix for random crashing issues caused by the stock design implementation of TechniSat's iap2 driver

### Spatial Audio / Dolby Atmos Surround Sound

- Apple Music in Atmos over CarPlay, decoded on the head unit and mixed down to the stereo pair
- With selectable sound modes
- Works with a USB cable and over Wi-Fi in the wireless test build
- Work in progress: using all 6 channels for an external MOST amp
- No ETA

### Native wireless CarPlay

- CarPlay without a USB cable or a third-party dongle
- Uses the Bluetooth and WiFi of the HU
- Same as with a cable:
  - media info, cover and shuffle in the cluster
  - telephony and turn by turn in the cluster
  - altscreen in cluster
  - ambient light and Dolby Atmos
  - native custom full-link settings menu
- Tested with iPhone 14 Pro and iPhone 15 Pro on iOS 18 and 27 on my HU
- Test build only, no ETA
- More info in the [wiki](https://github.com/xPaiiN/mst2-carplay-vc/wiki/Wireless-CarPlay)

#### Device manager

- Can replace the stock device manager in the Full Link settings
- Shows all phones and their connection status (wireless, USB or Bluetooth only)
- Connect, disconnect and remove a phone
- Switch between two iPhones or between wireless CarPlay and USB
- Select the main iPhone and have it connect automatically when starting the car

## CarPlay map in the Virtual Cockpit (paid solution)

CarPlay maps right in the Virtual Cockpit. Apple Maps or Google Maps as a second CarPlay screen in the Virtual Cockpit. The main patch remains free and updated for media and some other stuff in the future.

### Features

- Zoom with the steering wheel
- Cycle through chosen layouts
  - Map area, cluster layout, turn cards, lanes and arrival times are set individually for every cluster layout
- Auto light and dark mode
  - Waze: a bug currently prevents dark mode on the cluster, it's already fixed in the Waze beta
- Turn arrow and lanes keep running natively
- Speed signs, stop signs, traffic lights, traffic jams and road hazards supported (Some features are exclusive to Apple Maps)
- Successfully tested with Apple Maps, Google Maps, Waze, Pelican, Blitzer.de PRO (+ more supported apps)
- Supports Liquid Glass for iOS 26+
- Optimized for daily driving
- Option to turn off maps, to reduce load on the iPhone
- Works wirelessly with some third-party dongles (e.g. Carlinkit 5.0)
- Comes bundled with this main patch + more features for a full CarPlay integration

Made individually, will not be published here. Shoot me a DM on [Telegram](https://t.me/lelon99).

Sneak peeks:

|                  Analog gauges, Apple Maps                   |
| :----------------------------------------------------------: |
| <img src="https://github.com/xPaiiN/mst2-carplay-vc/blob/main/pics/22.jpg" width="1240"> |

| Fullscreen, Apple Maps | Fullscreen, Google Maps |
| :----------------------------------------------------------: | :----------------------------------------------------------: |
| <img src="https://github.com/xPaiiN/mst2-carplay-vc/blob/main/pics/24.jpg" width="620"> | <img src="https://github.com/xPaiiN/mst2-carplay-vc/blob/main/pics/25.jpg" width="620"> |

| Cupra layout, Google Maps (iOS 27) | Cupra layout, Waze (iOS 27) |
| :----------------------------------------------------------: | :----------------------------------------------------------: |
| <img src="https://github.com/xPaiiN/mst2-carplay-vc/blob/main/pics/38.jpg" width="620"> | <img src="https://github.com/xPaiiN/mst2-carplay-vc/blob/main/pics/39.jpg" width="620"> |

| Cupra layout, Waze | Cupra layout, Waze zoomed |
| :----------------------------------------------------------: | :----------------------------------------------------------: |
| <img src="https://github.com/xPaiiN/mst2-carplay-vc/blob/main/pics/37.jpg" width="620"> | <img src="https://github.com/xPaiiN/mst2-carplay-vc/blob/main/pics/26.jpg" width="620"> |

| Cupra layout, Apple Maps | Analog gauges, Google Maps |
| :----------------------------------------------------------: | :----------------------------------------------------------: |
| <img src="https://github.com/xPaiiN/mst2-carplay-vc/blob/main/pics/27.jpg" width="620"> | <img src="https://github.com/xPaiiN/mst2-carplay-vc/blob/main/pics/23.jpg" width="620"> |

| Analog gauges, alternative Google Maps | Option to turn off maps to reduce load on iPhone |
| :----------------------------------------------------------: | :----------------------------------------------------------: |
| <img src="https://github.com/xPaiiN/mst2-carplay-vc/blob/main/pics/28.jpg" width="620"> | <img src="https://github.com/xPaiiN/mst2-carplay-vc/blob/main/pics/29.jpg" width="620"> |
