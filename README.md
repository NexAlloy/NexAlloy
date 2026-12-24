# SexAlloy

SexAlloy is an LSPosed module that removes ads and adds extra features to popular Android apps on a rooted phone, without modifying the apps themselves.

This repository is the maintained continuation of [SexAlloy](https://github.com/gnadgnaoh/SexAlloy) (originally forked from [NexAlloy](https://github.com/NexAlloy/NexAlloy)), keeping extra apps working on newer versions while staying up to date with upstream.

## Download

- **Stable release**: [You should use this](https://github.com/neyako/SexAlloy/releases/latest)
- **Nightly build**: [If you really want latest](https://github.com/neyako/SexAlloy/releases/tag/autobuild)

## Install

1. Install the APK. It shows up on your phone as **NexAlloy**.
2. Open LSPosed, enable NexAlloy, and tick the apps you want to use it with.
3. Force stop and reopen each ticked app.
4. Open the NexAlloy app to turn individual features on or off for each app. For YouTube and YouTube Music, extra options also appear inside each app's own Settings menu.

## Supported apps and features

Features marked *(off by default)* can be enabled in the NexAlloy app. Tap an app to see its features.

<details>
<summary><b>YouTube</b></summary>

- Remove general ads, video ads, and Premium promotions
- SponsorBlock (skip sponsors and other unwanted segments)
- Return YouTube Dislike (dislike counts, plus like counts and ratios on feed thumbnails)
- DeArrow (community titles and thumbnails, or video frame thumbnails)
- Background playback, including for kids videos
- AI channel filter and reporting (AiSList)
- Add to queue
- Swipe controls for volume, brightness, playback speed, and seeking
- Seekbar options (tap to seek, slide to seek, thumbnail previews, hide seekbar, live stream seeking and extended rewind)
- Remove tracking from shared links
- Always open the Android system share sheet
- Hide and customize navigation bar buttons and toolbar
- Remember default video quality, show quality button, and use the advanced quality menu
- Video player button to copy video links
- Copy video titles and comments by long-pressing
- Download videos in-app or open an external downloader app
- Download images and GIFs from community posts
- Translate community posts
- Custom playback speeds, remember default speed, and speed button in player
- Hide layout components, Shorts components, feed menu items, and video action buttons
- Stop Shorts from resuming on app startup
- Always use the original audio track
- Disable or force HDR, and disable VP9 or AV1 video formats
- Stop captions from turning on automatically
- Disable popups asking to sign in to or connect to a TV
- Fix missing avatars and channel images blocked in some regions
- Change start page and top-left header logo
- Search inside the current channel
- Whitelist specific channels for ads or playback speed

</details>

<details>
<summary><b>YouTube Music</b></summary>

- Remove music video ads, fullscreen ads, and Premium promotions (including the "Get Music Premium" label)
- Background playback, including for kids videos
- Hide the navigation bar, labels, or buttons (including the Upgrade button)
- Play audio without video
- Download songs in-app or with an external downloader app, with download status
- Smart downloads: automatically download songs you play often and remove them when you stop playing them (turn on in YouTube Music settings)
- Remove tracking from shared links

</details>

<details>
<summary><b>Instagram</b></summary>

- Hide feed, Reels, Stories, sponsored, and paid partnership ads
- Hide creator "Paid partnership" reels in the Reels tab *(off by default)*
- Hide creator-boosted reels in the Reels tab *(off by default)*
- Block ad and analytics traffic across Feed, Reels, Stories, and Explore
- Skip recurring contacts and location setup prompts
- Remove tracking from copied links
- Open web links in your default browser without click tracking
- Hide DM read receipts while keeping chats marked read on your phone
- Hide typing indicator in DMs
- View stories without appearing in the viewer list
- Watch live streams without appearing as a viewer
- Hide your "Active now" status while still seeing others'
- Open view-once and replayable media without notifying the sender
- Keep unexpired view-once and replayable media openable permanently
- Keep disappearing (vanish mode) messages from being deleted on your phone
- Block screenshot notifications and allow screenshots in DMs, stories, and reels
- Keep direct messages (including photos, videos, and voice messages) visible after the sender unsends them
- Show the exact time someone was last active
- Download reels, posts (single or full carousel), stories (separate video and still photo options when a story has music), and profile pictures
- Download voice messages, disappearing media (including view-once), comment photos and GIFs, and received instants (quicksnaps)
- Upload instants from your gallery
- Upload video stories at up to 1080p instead of 720p
- Copy direct media links from post and reel menus *(off by default)*
- Sort downloads into folders by username *(off by default)*
- Add date and time to downloaded filenames *(off by default)*
- Show whether a profile follows you back, with an optional colored status chip
- Add a Saved bookmark tab directly on your profile
- Show a count and clickable list of accounts mentioned in a story
- Show exact timestamps on posts, comments, reels, and stories

</details>

<details>
<summary><b>Threads</b></summary>

- Hide ads, sponsored posts, and ads in replies
- Block ad and analytics traffic
- Remove tracking from copied or shared links and expand short share links
- Stop Threads from detecting screenshots
- Save videos from posts at best quality

</details>

<details>
<summary><b>Facebook</b></summary>

- Hide sponsored feed posts, Reels ads, game ads, and banner ads
- Hide mid-roll ad breaks and sponsored cards in videos and live replays
- Hide sponsored posts on profile pages and sponsored search results
- Hide affiliate shopping cards on reels, posts, and comments
- Request an ad-free session so sponsored content (including Stories tray ads) is not sent
- Aggressive banner and ad-break blocking *(off by default)*
- Block background ad pre-downloading, ad telemetry, and usage analytics uploads
- Stop Facebook from serving ads inside other apps *(off by default)*
- View stories without appearing in the viewer list
- Hide your "Active now" status while still seeing others'
- Hide typing indicator when writing comments
- Allow screenshots and screen recordings everywhere, and block screenshot detection
- Open real link destinations directly instead of Facebook redirect links
- Open web links in your default browser without click tracking
- Remove tracking tags from shared or copied links
- Upload video stories in high quality
- Download any photo, reel, story (including with music), or video at best quality

</details>

<details>
<summary><b>Messenger</b></summary>

- Hide promotion banners in the chat list, inside chats, and in chats started from business ads
- Hide read receipts when opening chats, including end-to-end encrypted chats
- Hide typing indicator in normal and end-to-end encrypted chats
- Hide your "Active now" status while still seeing others'
- View stories without appearing in the viewer list
- Allow screenshots of protected chat media (including view-once and Quicksnap) without notifying the sender
- Save photos and videos from other people's stories
- Send HD JPEG photos at full size, up to 20 MB *(off by default)*
- Send videos as original files without recompression when allowed, up to 25 MB *(off by default)*
- Block usage analytics, ad attribution, and inbox or ad link tracking

</details>

<details>
<summary><b>TikTok and TikTok (Asia)</b></summary>

- Remove sponsored videos from For You, Following, Friends, profile, and search feeds
- Skip full-screen startup splash ads
- Hide TikTok Shop product cards in the For You feed
- Hide "Paid partnership", commission, and affiliate posts
- Hide videos using paid promoted sounds *(off by default)*
- Save videos and photos without the TikTok watermark
- Save videos, photos, GIFs, and Live Photos even when the creator disabled downloads
- Download the sharpest available video version
- Save sounds, video covers, and stories from the share sheet
- Long-press profile pictures to save at full size
- Save comment photos without watermark
- Upload all videos in HD automatically
- Ghost mode: hide story views, profile visits, typing indicator, and video view history
- Hide your online status while still seeing friends'
- Allow screenshots and screen recordings on protected screens, and lift Circle to Search blocks
- Stop TikTok from detecting screenshots and recordings
- Remove tracking parameters from shared or copied links
- Open profile and story links in your default browser
- Block analytics, attribution, and crash reporting *(off by default; stops For You feed learning)*
- Browse the feed without being forced to sign in
- Use web-based Google sign-in if native sign-in fails *(off by default)*
- Dismiss browsing puzzle popups *(off by default)*
- Long-press bios to copy them, and copy usernames, user IDs, or video IDs from the share sheet
- Copy comment text without the username prefix
- Show exact numbers for likes, comments, and other counts
- Show whether a profile follows you back and mark non-followers in your lists
- Auto-translate comments as they appear *(off by default)*
- Keep video descriptions and captions in their original language even when auto-translate is on *(off by default)*

</details>

<details>
<summary><b>Zalo</b></summary>

- Hide and filter sponsored ads in the timeline (Nhật ký) feed
- Hide ad rows in the Messages (Tin nhắn) tab
- Hide sponsored items in stories and ads in Zalo Video
- Turn off Story and Community ad slots
- Block Adtima ad requests (including video and offline ads), ad tracking, and third-party ad networks
- Block crash reporting, analytics, and advertising ID collection
- Hide read receipts ("Đã xem") in direct and group chats while keeping delivered status
- Hide typing indicator ("Đang nhập") in direct and group chats
- Keep seeing others' online status even when yours is hidden
- View friends' stories without appearing in their viewer list
- Keep recalled messages visible in chat
- Download friends' stories, photos, videos, profile pictures, and timeline posts
- Send photos in Original quality by default
- Keep locally stored chat files openable after Zalo marks them expired
- Keep the Google Drive photo backup option available
- Auto-record one-to-one voice and video call audio to `Recordings/Zalo Call Recordings` *(off by default; check local call-recording laws before enabling)*

</details>

<details>
<summary><b>Reddit</b></summary>

- Hide ads
- Remove tracking from shared links
- Skip the forced startup login screen and browse as a guest

</details>

<details>
<summary><b>X (Twitter)</b></summary>

- Filter promoted posts, modules, and Google SSP ads
- Hide "Who to follow", "Today's news", suggested communities, and pinned-post/bookmark reminders
- Hide "Videos for you" carousels *(off by default)*
- Show sensitive media
- Open canonical URLs instead of `t.co` short links
- Hide Premium upsells (home bar, profile, drawer, and posts)
- Customize the sharing domain and remove tracking parameters from shared links
- Customize the navigation drawer
- Set default media tab and profile photos grid
- In-app Piko settings
- Unlock media downloads and offline video saving
- Show the translate option on all posts
- View poll results without voting
- Hide the "New posts" banner at the top of the timeline
- Disable Haze blur effects in the Compose UI

</details>

<details>
<summary><b>Gmail</b></summary>

- Hide sponsored ad rows in the inbox

</details>

<details>
<summary><b>Google (Discover)</b></summary>

- Hide promoted ad cards in the Google Discover feed

</details>

<details>
<summary><b>Google Photos</b></summary>

- Unlock Pixel exclusive features, including unlimited photo storage
- Choose which Camera/DCIM folders to back up individually instead of backing up all of them automatically *(off by default)*

</details>

<details>
<summary><b>SoundCloud</b></summary>

- Unlock SoundCloud Go+ features (ad-free listening, high-quality audio, offline listening)
- Block SoundCloud analytics
- Hide cookie and consent popups

</details>

<details>
<summary><b>Strava</b></summary>

- Unlock subscription features (Routes, Matched Runs, Segment Efforts)
- Hide subscription prompts

</details>

<details>
<summary><b>AllTrails</b></summary>

- Unlock Peak membership features

</details>

<details>
<summary><b>Photomath</b></summary>

- Unlock Photomath Plus and textbook access

</details>

<details>
<summary><b>Proton VPN</b></summary>

- Unlock VPN Plus app features while routing through free servers, and skip the post-login upgrade prompt
- Show only free server locations in Countries and Search and connect to the one you pick
- Hide paid-only settings, upgrade banners, and special offers
- Remove the cooldown delay when switching servers
- Block telemetry and analytics

</details>

## Credits

- [ChsBuffer](https://github.com/ChsBuffer) and [NexAlloy](https://github.com/NexAlloy/NexAlloy) (upstream project)
- [gnadgnaoh](https://github.com/gnadgnaoh/SexAlloy) (original SexAlloy fork)
- [Morphe](https://morphe.software), [ReVanced](https://revanced.app), and [Piko](https://github.com/crimera/piko) (the patches this project is built on)
- [DexKit](https://luckypray.org/DexKit/en/) (runtime dex parsing)

Licensed under [GPL-3.0](LICENSE). For development and build notes, see [DEVELOPMENT.md](DEVELOPMENT.md).
