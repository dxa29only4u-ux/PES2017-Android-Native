#!/usr/bin/env python3
"""Apply the PES 2017 launcher shell to a pinned Winlator Android source checkout."""
from pathlib import Path
import shutil
import sys

ROOT = Path(sys.argv[1]).resolve() if len(sys.argv) > 1 else Path("winlator-app").resolve()
if not (ROOT / "app/build.gradle").is_file():
    raise SystemExit(f"Winlator source not found: {ROOT}")

def replace_once(path: str, old: str, new: str) -> None:
    file = ROOT / path
    content = file.read_text(encoding="utf-8")
    count = content.count(old)
    if count != 1:
        raise SystemExit(f"Patch precondition failed for {path}: expected one match, got {count}")
    file.write_text(content.replace(old, new, 1), encoding="utf-8")

replace_once(
    "app/build.gradle",
    "applicationId 'com.winlator'",
    "applicationId 'org.dx29.pes2017native'",
)
replace_once(
    "app/build.gradle",
    "versionCode 34",
    "versionCode 1",
)
replace_once(
    "app/build.gradle",
    'versionName "11.3"',
    'versionName "0.1.0"',
)
replace_once(
    "app/src/main/java/com/winlator/core/AppUtils.java",
    'public static final String INTERNAL_STORAGE = "/data/data/com.winlator/storage";',
    'public static final String INTERNAL_STORAGE = "/data/data/org.dx29.pes2017native/storage";',
)
replace_once(
    "app/src/main/AndroidManifest.xml",
    'android:authorities="com.winlator.FileProvider"',
    'android:authorities="org.dx29.pes2017native.FileProvider"',
)
replace_once(
    "app/src/main/res/values/strings.xml",
    '<string name="app_name">Winlator</string>',
    '<string name="app_name">PES 2017 Android</string>',
)

replace_once(
    "app/src/main/java/com/winlator/core/FileUtils.java",
    '"com.winlator.FileProvider"',
    '"org.dx29.pes2017native.FileProvider"',
)
replace_once(
    "app/src/main/cpp/winlator/include/winlator.h",
    '/data/data/com.winlator/cache',
    '/data/data/org.dx29.pes2017native/cache',
)
replace_once(
    "app/src/main/cpp/vortekrenderer/include/vortek.h",
    '/data/data/com.winlator/files/rootfs/tmp/.vortek/V0',
    '/data/data/org.dx29.pes2017native/files/rootfs/tmp/.vortek/V0',
)
replace_once(
    "app/src/main/cpp/gladiorenderer/include/gladio.h",
    '/data/data/com.winlator/files/rootfs/tmp/.X11-unix/X0',
    '/data/data/org.dx29.pes2017native/files/rootfs/tmp/.X11-unix/X0',
)
replace_once(
    "app/src/main/res/menu/main_menu.xml",
    'android:id="@+id/menu_item_containers" android:title="@string/containers"',
    'android:id="@+id/menu_item_containers" android:title="@string/pes2017_launcher"',
)
replace_once(
    "app/src/main/res/values/strings.xml",
    '<string name="app_name">PES 2017 Android</string>',
    '<string name="app_name">PES 2017 Android</string>\n    <string name="pes2017_launcher">PES 2017 Launcher</string>',
)

activity_path = ROOT / "app/src/main/java/com/winlator/MainActivity.java"
activity = activity_path.read_text(encoding="utf-8")
old_nav = """                showFragment(new ContainersFragment());
                break;"""
if activity.count(old_nav) != 1:
    raise SystemExit("Patch precondition failed: MainActivity containers navigation")
activity = activity.replace(
    old_nav,
    """                showFragment(new PES2017Fragment());
                break;""",
    1,
)
old_back = """            else if (currentFragment instanceof ContainersFragment) {
                finish();
            }
        }

        showFragment(new ContainersFragment());"""
new_back = """            else if (currentFragment instanceof PES2017Fragment) {
                finish();
            }
        }

        showFragment(new PES2017Fragment());"""
if activity.count(old_back) != 1:
    raise SystemExit("Patch precondition failed: MainActivity back navigation")
activity = activity.replace(old_back, new_back, 1)
activity_path.write_text(activity, encoding="utf-8")

fragment_path = ROOT / "app/src/main/java/com/winlator/PES2017Fragment.java"
fragment_path.write_text(Path(__file__).with_name("PES2017Fragment.java").read_text(encoding="utf-8"), encoding="utf-8")

notice = ROOT / "app/src/main/assets/PES2017-THIRD-PARTY-NOTICES.txt"
notice.write_text(
    "PES 2017 Android standalone launcher\n"
    "This application shell is derived from Winlator app source (LGPL-2.1).\n"
    "Upstream source: https://github.com/brunodev85/winlator-app\n"
    "Pinned upstream commit: dce5d3f6486ad36981ec0d74e780f99e5a0a4530\n"
    "Runtime components include Wine, Box64, Mesa/Turnip, DXVK, zstd and related libraries.\n"
    "Their respective source code, notices and licenses remain applicable.\n"
    "This project does not include PES 2017 executables, CPKs, cracks or proprietary game assets.\n",
    encoding="utf-8",
)
shutil.copyfile(ROOT / "LICENSE", ROOT / "app/src/main/assets/THIRD-PARTY-LICENSE-LGPL-2.1.txt")
print(f"Applied PES 2017 launcher patch to {ROOT}")
