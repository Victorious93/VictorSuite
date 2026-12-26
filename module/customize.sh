#!/system/bin/sh

# VictorSuite System App module: install-time checks.
# Sourced by the Magisk, KernelSU and APatch module installers (never run directly).
# The installer already defines ui_print, abort, set_perm, set_perm_recursive,
# API, ARCH, MODPATH and ZIPFILE.
#
# VictorSuite is GPLv3. This module is optional: VictorSuite runs fully without it.


VS_PKG="com.termux"
VS_APK="$MODPATH/system/priv-app/VictorSuite/VictorSuite.apk"
VS_PERMS="$MODPATH/system/etc/permissions/privapp-permissions-com.termux.xml"

ui_print " "
ui_print " VictorSuite System App (optional)"
ui_print "*******************************"

# --- Which root manager is installing ---
if [ "${KSU:-}" = "true" ]; then
  ui_print "- Root manager: KernelSU ${KSU_VER:-} (${KSU_VER_CODE:-?})"
elif [ "${APATCH:-}" = "true" ]; then
  ui_print "- Root manager: APatch ${APATCH_VER:-} (${APATCH_VER_CODE:-?})"
elif [ -n "${MAGISK_VER_CODE:-}" ]; then
  ui_print "- Root manager: Magisk ${MAGISK_VER:-} (${MAGISK_VER_CODE})"
else
  ui_print "- Root manager: unknown (continuing)"
fi
ui_print "- Device: API ${API:-?}, ABI ${ARCH:-?}"

# --- Android version: VictorSuite needs API 23 (Android 6.0) or newer ---
if [ -n "${API:-}" ] && [ "$API" -lt 23 ] 2>/dev/null; then
  abort "! VictorSuite needs Android 6.0 (API 23) or newer; this device is API $API."
fi

# --- The APK must be present ---
if [ ! -f "$VS_APK" ]; then
  abort "! VictorSuite.apk is missing from this zip. Use a module zip built by CI."
fi

# --- ABI: the bundled APK should be universal; warn if this device's ABI is absent ---
vs_abi=""
case "${ARCH:-}" in
  arm64) vs_abi="arm64-v8a" ;;
  arm)   vs_abi="armeabi-v7a" ;;
  x64)   vs_abi="x86_64" ;;
  x86)   vs_abi="x86" ;;
esac
if [ -n "$vs_abi" ]; then
  if unzip -l "$VS_APK" 2>/dev/null | grep -q "lib/$vs_abi/"; then
    ui_print "- APK contains native libraries for $vs_abi."
  elif unzip -l "$VS_APK" 2>/dev/null | grep -q "lib/"; then
    abort "! The bundled APK has no native libraries for $vs_abi. Use the universal APK."
  else
    ui_print "! Could not inspect native libraries inside the APK; continuing."
  fi
fi

# --- Existing com.termux install: signature must match ---
# A system app can only be updated by an APK signed with the same certificate, and a
# user-installed com.termux (official Termux, or a differently signed VictorSuite build)
# with a different signature blocks or conflicts with the system copy.
vs_existing=""
if command -v pm >/dev/null 2>&1; then
  vs_existing=$(pm path "$VS_PKG" 2>/dev/null | head -n 1 | sed 's/^package://')
fi
if [ -n "$vs_existing" ]; then
  ui_print "- com.termux is already installed: $vs_existing"
  case "$vs_existing" in
    /data/app/*)
      ui_print "! It is a user-installed app. After reboot Android keeps it as an"
      ui_print "! update of the system app ONLY if both are signed with the same key."
      ui_print "! If the signatures differ, the install fails or the user app wins."
      ui_print "! Back up first (VictorSuite backup), then uninstall the user app if needed."
      ;;
    *)
      ui_print "- It is already a system app; this module replaces or overlays that copy."
      ui_print "! The bundled APK must be signed with the same key as the installed one."
      ;;
  esac
else
  ui_print "- No existing com.termux install detected (or pm is unavailable in recovery)."
fi

# --- Permissions ---
set_perm_recursive "$MODPATH/system" 0 0 0755 0644
set_perm "$VS_APK" 0 0 0644
[ -f "$VS_PERMS" ] && set_perm "$VS_PERMS" 0 0 0644

ui_print "- Installed to /system/priv-app/VictorSuite (privileged)."
ui_print "- Reboot to activate. To undo: disable or remove this module and reboot."
ui_print " "
