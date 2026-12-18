import { ScrollView, Text, StyleSheet } from "react-native";

export default function AboutScreen() {
  return (
    <ScrollView style={styles.page} contentContainerStyle={styles.content}>
      <Text style={styles.title}>Sound Vault</Text>
      <Text style={styles.text}>Paste a supported playlist URL, choose a bitrate and tap Download playlist. Only download audio you have permission to save.</Text>
      <Text style={styles.heading}>Finding your music</Text>
      <Text style={styles.text}>Open Music/SoundVault in your file manager. Each playlist has its own folder. Completed MP3s remain there when you stop a download.</Text>
      <Text style={styles.heading}>Background downloads</Text>
      <Text style={styles.text}>Allow notifications to follow progress and stop downloads while using other apps. Restart the playlist to check for missing songs.</Text>
      <Text style={styles.heading}>Privacy</Text>
      <Text style={styles.text}>The downloader contacts the media sites in your playlist. Download logs and working files stay on your device. Music saved in shared storage is available to other apps with audio access.</Text>
      <Text style={styles.heading}>Open source</Text>
      <Text style={styles.text}>Sound Vault uses yt-dlp, FFmpeg and youtubedl-android. The combined app is distributed under GPLv3.</Text>
      <Text selectable style={styles.text}>https://github.com/rajasherafgun/SoundVault</Text>
    </ScrollView>
  );
}

const styles = StyleSheet.create({
  page: { flex: 1, backgroundColor: "#101214" },
  content: { padding: 24, paddingTop: 64, paddingBottom: 90 },
  title: { color: "#b7f46d", fontWeight: "700", fontSize: 32 },
  heading: { color: "#fff", fontWeight: "600", fontSize: 20, marginTop: 22 },
  text: { color: "#ddd", fontSize: 16, lineHeight: 24, marginTop: 10 },
});
