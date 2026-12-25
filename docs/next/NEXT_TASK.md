# Next task: editor icons and external storage

Written 25 Dec 2026. Built on 25 Dec 2026; not yet compiled or tried on hardware.

## 1. Editor icons
- Change the icons for all three editors (photo, audio, video) in Tools.
- They must not match the Home category cards (image, headphones, video camera), or people may think they are shortcuts to those cards.

## 2. Home page with external storage
- Home stays one page.
- When OTG or a memory card is connected, add a card for it below the current cards, on its own full-width row.
- Show only the card for what is connected: OTG shows the OTG card, a memory card shows the memory card one.
- The card shows notices such as "Connected to ..." or "Disconnected", and details.
- Tapping the card opens its folders and files, like Browse.

## 3. Support for what is on the device
- Support these devices and their storage properly: read what they hold.
- Their music, images and so on also appear in Audio, Images and the other categories.
- In those lists (list form), each such item has a tag icon: OTG or memory card.

## 4. Copy and move
- Copy and move files and folders between phone, OTG and memory card, in every direction.

## Keep to these
- The app works with no internet.
- The owner does not like cards as a general style; the Home cards above are the existing design.

## Notes for whoever builds it (suggestions, check in the code)
- The app already lists volumes with a `removable` flag (see the drawer's storage panel).
- Android does not always say plainly whether a removable volume is USB or SD; test on real hardware.
- Handle unplugging during a copy or move: never delete the source until the copy is verified.

## Where the project stands
- The latest editor, studio, video and About changes have not been compiled.
- MP3 needs LAME 3.100 `libmp3lame` and `include` in `app/src/main/cpp/lame/`.
- The full SIL OFL text for the PdfBox fonts is still to be added.
- Video editor tools are still to be designed.
