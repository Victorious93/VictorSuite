#!/data/data/com.termux/files/usr/bin/sh
# Victorious Framework · VictorSuite: File Browser installer (arm64).
# Downloads the official release over HTTPS, checks its SHA-256, and creates a random admin
# password. File Browser then listens on this phone only (127.0.0.1:19957).
set -e
VERSION=v2.63.23
ASSET=linux-arm64-filebrowser.tar.gz
SHA256=c55b3450b6ac07ef73b5b49f0b2955a8e755100b71af1df73f9e5d25b12fd27a
URL="https://github.com/filebrowser/filebrowser/releases/download/$VERSION/$ASSET"
echo "File Browser $VERSION (arm64) from https://github.com/filebrowser/filebrowser"
echo "It will listen on this phone only: http://127.0.0.1:19957"
cd "$HOME"
rm -rf .filebrowser
mkdir .filebrowser
cd .filebrowser
command -v curl > /dev/null 2>&1 || pkg install -y curl
curl -fL --proto '=https' --tlsv1.2 -o "$ASSET" "$URL"
echo "$SHA256  $ASSET" | sha256sum -c -
tar xzf "$ASSET" filebrowser
rm -f "$ASSET"
chmod 700 filebrowser
DB="$HOME/filebrowser.db"
if [ ! -f "$DB" ]; then
  PASS=$(head -c 24 /dev/urandom | base64 | tr -d '/+=' | cut -c1-16)
  ./filebrowser -d "$DB" config init > /dev/null
  ./filebrowser -d "$DB" users add admin "$PASS" --perm.admin > /dev/null
  echo "Login: admin / $PASS (shown once; you can change it in File Browser's settings)"
  # New database, new password: the one-time admin/admin check has nothing to do.
  mkdir -p "$HOME/.victorsuite_history"
  touch "$HOME/.victorsuite_history/filebrowser-login-checked"
else
  echo "Kept the existing File Browser database ($DB) and its login."
  echo "If it still uses admin/admin, VictorSuite replaces it in your next terminal session"
  echo "and saves the new login in ~/.victorsuite_history/filebrowser-login.txt"
fi
echo "Installed. It starts with each new terminal session."
