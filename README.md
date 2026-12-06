# VoiceCraft AI

Voice-controlled Minecraft assistant. Client-side Fabric mod for **Minecraft Java 1.21.11**.

Hold **V** → speak → the mod recognizes your speech offline (Vosk), works out what you want,
builds the Minecraft command, and sends it through normal chat so the **server** validates permissions.

## Install
1. Install Fabric Loader + Fabric API for 1.21.11.
2. Drop `VoiceCraftAI-1.0.0.jar` into `mods/`.
3. First use downloads a small Vosk speech model (~40 MB, Apache-2.0) into `<game dir>/voicecraft_ai/models/`.
   (Turn off auto-download in settings and put the model there manually if you prefer.)

## Build
Push to GitHub, open **Actions → build**, download the `VoiceCraftAI` artifact (the jar).

## Use
- Default key `V` (change in Controls). Push-to-talk or toggle mode.
- Settings: **Options → VoiceCraft AI Settings** (button top-left of the Options screen).
- Examples: "give me 32 golden apples", "give me diamond armor with protection two",
  "set my game mode creative", "set Steve's gamemode to creative", "make it day", "teleport me to Steve".

## Commands implemented
give, gamemode, time, weather, teleport, effect, experience, clear, kill, summon, difficulty, gamerule,
locate, enchant (held item), spawnpoint, setworldspawn, say, tell, title.

Not implemented yet: setblock, fill, clone, attribute, team, tag, playsound, stopsound, particle,
online speech recognition.

## Notes
- Offline only. No audio is stored or sent anywhere. The mic is only open while you hold the key.
- Hinglish uses the Indian-English model. Hindi (Devanagari) uses the Hindi model with a small word dictionary.
- Broad / destructive commands (everyone, other players, clear, kill, gamerule, difficulty...) always ask for confirmation.
- Success is only shown when the server sends a non-error reply. If the server sends nothing, the HUD says so.
- Vosk natives are bundled inside the jar (jar-in-jar). If the speech engine fails to load, the HUD shows an error and the log has details.

Author: Nebrion Verse
