# Publishing Crosshair Maker

## 1. Put the code on GitHub

1. Create a free account at https://github.com if you don't have one.
2. Create a new **empty** public repository named `crosshair-maker` (no README, no license; this project already has both).
3. In this folder, run:

   ```
   git remote add origin https://github.com/nickixd10/crosshair-maker.git
   git push -u origin main
   ```

   (Or use GitHub Desktop: *File → Add local repository*, then *Publish repository*.)

The GitHub Action in `.github/workflows/build.yml` then builds every version automatically. The jars appear under *Actions → latest run → Artifacts*.

## 2. Build the jars yourself (optional)

Install JDK 25 (for example from https://adoptium.net), then run `./gradlew build` (Windows: `gradlew.bat build`). The jars end up in `build/libs/`.

## 3. Create the Modrinth project

1. Go to https://modrinth.com, log in, click **Create a project**.
2. Name: `Crosshair Maker`, URL: `crosshair-maker`, type: Mod.
3. Description: paste `docs/modrinth-description.md`.
4. Settings:
   - **Client side: Required**, **Server side: Unsupported** (it is a client-only mod)
   - License: **MIT**
   - Source code link: your GitHub repository
   - Issues link: `https://github.com/nickixd10/crosshair-maker/issues`
   - Categories: *Utility*, *Decoration*, plus *Fabric*
5. Upload one **version** per jar (from the GitHub Release, or `build/libs/`):

   | File | Game versions | Loader | Dependency |
   |---|---|---|---|
   | `...+mc26.4.1.jar` | 26.4, 26.4.1 | Fabric | Fabric API (required), Mod Menu (optional) |
   | `...+mc26.3.jar` | 26.3 | Fabric | Fabric API (required), Mod Menu (optional) |
   | `...+mc26.2.jar` | 26.2 | Fabric | Fabric API (required), Mod Menu (optional) |
   | `...+mc26.1.2.jar` | 26.1, 26.1.1, 26.1.2 | Fabric | Fabric API (required), Mod Menu (optional) |
   | `...+mc1.21.11.jar` | 1.21.11 | Fabric | Fabric API (required), Mod Menu (optional) |
   | `...+mc1.21.10.jar` | 1.21.9, 1.21.10 | Fabric | Fabric API (required), Mod Menu (optional) |
   | `...+mc1.21.8.jar` | 1.21.6, 1.21.7, 1.21.8 | Fabric | Fabric API (required), Mod Menu (optional) |
   | `...+mc1.21.5.jar` | 1.21.5 | Fabric | Fabric API (required), Mod Menu (optional) |
   | `...+mc1.21.4.jar` | 1.21.4 | Fabric | Fabric API (required), Mod Menu (optional) |
   | `...+mc1.21.1.jar` | 1.21, 1.21.1 | Fabric | Fabric API (required), Mod Menu (optional) |
   | `...+mc1.20.6.jar` | 1.20.5, 1.20.6 | Fabric | Fabric API (required), Mod Menu (optional) |
   | `...+mc1.20.4.jar` | 1.20.3, 1.20.4 | Fabric | Fabric API (required), Mod Menu (optional) |
   | `...+mc1.20.1.jar` | 1.20, 1.20.1 | Fabric | Fabric API (required), Mod Menu (optional) |

   Version number: e.g. `2.1.0+mc26.3`. Changelog: copy from `CHANGELOG.md`.
6. Add an icon later (512×512 PNG). Upload the pictures from `docs/screenshots/` in the Gallery tab.
7. Click **Submit for review**.

## What helps the Modrinth review

Modrinth moderators check the project by hand. These things help it pass quickly:
- Public source code link (GitHub) and a clear license: done (MIT).
- A description that explains what the mod does, with no clickbait and no external download links.
- Correct client/server side settings and correct dependencies (Fabric API).
- **No copyrighted content**: all crosshairs are drawn by the mod's own code, no textures from other games or apps are included.
- The title and summary match the mod. Don't name other games, apps or brands (for example other crosshair apps) in the title or description.

## Releasing an update

1. Change `mod_version` in `gradle.properties` and add an entry to `CHANGELOG.md`.
2. Commit and push to `main`.
3. The *Release* GitHub Action sees the new version, builds every Minecraft version and publishes a GitHub Release `v<version>` with the jars attached.
4. Upload those jars as new Modrinth versions.
