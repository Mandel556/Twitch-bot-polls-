#!/bin/bash
# Double-click this file to start the bot. Close the window to stop it.
cd "$(dirname "$0")"
if ! command -v java >/dev/null 2>&1; then
  echo 'Java is not installed. Download "JDK 21" from https://adoptium.net and run this again.'
  echo 'Or download the ready-made app from the Releases page - it needs no Java.'
  xdg-open "https://adoptium.net/temurin/releases/?version=21"
  read -r -p "Press Enter to close..."
  exit 1
fi
echo "Starting Twitch Poll Bot... (the first start downloads some files and can take a few minutes)"
chmod +x ./mvnw
./mvnw -q spring-boot:run
