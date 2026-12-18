# NEMESIS recording source

The source manifest pins 34 PCM recordings from `xwtk/hmg_nemesis`, commit
`ce60530efca9932f4474a25fb742fce80cfedd1d`, under its GNU AGPL 3.0 license.
These are external recording data, with a separate license from this application's
MIT code. No NEMESIS Java implementation is incorporated in the application.

`python3 scripts/prepare_nemesis_audio.py --out /absolute/output/pack` verifies
every upstream Git blob and uses ffmpeg to downmix/resample the 44.1 kHz stereo
recordings to 11.025 kHz mono. It retains the license, exact source paths, Git
hashes and conversion hashes. Original PCM remains beside the converted pack.

The pack is not included in default APK builds or public OTA assets. A separately
installed pack lives in the dashboard's private `files/engine-packs/nemesis-v1/`
directory. The app verifies each selected PCM file's SHA-256 before playing it;
missing or corrupt recordings never fall back to a generated sound.

The six profiles are GT FUSION V8, V8, Honda 3.2 V6, BAC Mono, Ferrari 458 and
BMW M1 Procar. The player's pitch follows this car's measured RPM; the NEMESIS EV
virtual gearbox and vehicle/control code are not included.
