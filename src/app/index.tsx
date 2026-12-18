import React, { useCallback, useEffect, useRef, useState } from "react";
import {
  AppState,
  View,
  Text,
  TextInput,
  TouchableOpacity,
  StyleSheet,
  ScrollView,
  StatusBar,
  PermissionsAndroid,
  Platform,
} from "react-native";
import Constants, { ExecutionEnvironment } from "expo-constants";

type PlaylistCounts = { saved: number; archived: number; total: number };

type DownloadStatus = PlaylistCounts & {
  running: boolean;
  stopped: boolean;
  url: string;
  quality: string;
  progress: number;
  eta: number;
  sequence: number;
  messages: string[];
};

export function HomeScreen() {
  const [counts, setCounts] = useState<PlaylistCounts | null>(null);
  const done = counts ? counts.saved + counts.archived : 0;
  const total = counts?.total || 0;
  const [url, setUrl] = useState("");
  const [quality, setQuality] = useState("320");
  const [downloading, setDownloading] = useState(false);
  const [stopping, setStopping] = useState(false);
  const [stopped, setStopped] = useState(false);
  const [requesting, setRequesting] = useState(false);
  const [notificationsOff, setNotificationsOff] = useState(false);
  const sequence = useRef(0);
  const [progress, setProgress] = useState(0);
  const [eta, setEta] = useState(0);
  const [logs, setLogs] = useState<string[]>([
    "[INFO] Application initialized",
  ]);

  function addLog(message: string) {
    const time = new Date().toLocaleTimeString();

    setLogs((previous) => [
      ...previous.slice(-199),
      `[${time}] ${message}`,
    ]);
  }

  // The Android service owns the transfer. Reconnect after locking or reopening the app.
  const refresh = useCallback(async () => {
    if (Platform.OS !== "android" || Constants.executionEnvironment === ExecutionEnvironment.StoreClient) return;
    const { default: engine } = await import("../../modules/music-downloader");
    const status: DownloadStatus | null = engine.getStatus(sequence.current);
    if (!status) return;
    sequence.current = status.sequence;
    setDownloading(status.running);
    setStopping(status.running && status.stopped);
    setStopped(!status.running && status.stopped);
    setCounts({ saved: status.saved, archived: status.archived, total: status.total });
    setProgress(Math.max(0, Math.min(100, status.progress)));
    setEta(status.eta);
    if (status.running) {
      setUrl(status.url);
      setQuality(status.quality);
    }
    if (status.messages.length) {
      setLogs(previous => [...previous, ...status.messages].slice(-200));
    }
  }, []);

  useEffect(() => {
    const sync = () => {
      if (AppState.currentState === "active") refresh().catch(error => addLog(String(error)));
    };
    sync();
    const subscription = AppState.addEventListener("change", sync);
    const timer = downloading ? setInterval(sync, 750) : undefined;
    return () => {
      subscription.remove();
      clearInterval(timer);
    };
  }, [downloading, refresh]);

  async function stopDownload() {
    const { default: engine } = await import("../../modules/music-downloader");
    engine.stopDownload();
    await refresh();
  }

  async function downloadPlaylist() {
    if (!/^https?:\/\/[^\s]+$/i.test(url.trim())) {
      addLog("[ERROR] Please enter an HTTP or HTTPS playlist URL");
      return;
    }
    if (downloading || requesting) return;
    setRequesting(true);
    try {
      if (Platform.OS !== "android" || Constants.executionEnvironment === ExecutionEnvironment.StoreClient) {
        addLog("[ERROR] Install the Sound Vault Android APK to download music. Expo Go can only preview the screen.");
        return;
      }
      if (Platform.Version < 29 && await PermissionsAndroid.request(
        PermissionsAndroid.PERMISSIONS.WRITE_EXTERNAL_STORAGE
      ) !== PermissionsAndroid.RESULTS.GRANTED) {
        addLog("[ERROR] Storage permission is needed to save MP3s to Music.");
        return;
      }
      if (Platform.Version >= 33) {
        const permission = await PermissionsAndroid.request(PermissionsAndroid.PERMISSIONS.POST_NOTIFICATIONS);
        setNotificationsOff(permission !== PermissionsAndroid.RESULTS.GRANTED);
      }
      const { default: engine } = await import("../../modules/music-downloader");
      engine.startDownload(url.trim(), quality);
      sequence.current = 0;
      await refresh();
    } catch (error) {
      addLog(`[ERROR] ${String(error)}`);
    } finally {
      setRequesting(false);
    }
  }

  return (
    <ScrollView
      style={styles.container}
      contentContainerStyle={styles.content}
      keyboardShouldPersistTaps="handled"
    >
      <StatusBar barStyle="light-content" />

      <Text style={styles.appName}>Sound Vault</Text>

      <Text style={styles.heading}>Your music.</Text>
      <Text style={styles.accentHeading}>Anywhere.</Text>

      <Text style={styles.subtitle}>
        Import your favourite playlists.
      </Text>

      <View style={styles.card}>
        <Text style={styles.label}>Playlist URL</Text>

        <TextInput
          style={styles.input}
          value={url}
          editable={!downloading}
          onChangeText={value => {
            setUrl(value);
            setStopped(false);
            setCounts(null);
          }}
          placeholder="Paste your playlist link..."
          placeholderTextColor="#777"
          autoCapitalize="none"
          autoCorrect={false}
          keyboardType="url"
        />

        <Text style={styles.label}>Audio quality</Text>

        <View style={styles.qualityRow}>
          {["128", "192", "320"].map((item) => (
            <TouchableOpacity
              key={item}
              disabled={downloading}
              onPress={() => setQuality(item)}
              style={[
                styles.qualityButton,
                quality === item && styles.selectedQuality,
              ]}
            >
              <Text
                style={[
                  styles.qualityText,
                  quality === item && styles.selectedText,
                ]}
              >
                {item} kbps
              </Text>
            </TouchableOpacity>
          ))}
        </View>

        <TouchableOpacity
          style={[styles.downloadButton, downloading && { backgroundColor: "#ff9087" }]}
          onPress={downloading ? stopDownload : downloadPlaylist}
          disabled={stopping || requesting}
          accessibilityRole="button"
        >
          <Text style={styles.downloadText}>
            {stopping ? "Stopping…" : downloading ? "Stop download" : "Download playlist"}
          </Text>
        </TouchableOpacity>
        {downloading && notificationsOff && (
          <Text style={{ color: "#ddd", marginTop: 12 }}>
            Enable notifications in Android settings to see progress and stop downloads from the notification bar.
          </Text>
        )}
        {!downloading && stopped && (
          <Text style={{ color: "#ddd", marginTop: 12 }}>Stopped. Completed MP3s are saved.</Text>
        )}
        {(downloading || counts) && (
          <View style={{ marginTop: 18 }} accessibilityLiveRegion="polite">
            <View style={{ flexDirection: "row", justifyContent: "space-between", flexWrap: "wrap" }}>
              <Text style={{ color: "#b7f46d", fontWeight: "700", fontSize: 18 }}>
                {total ? `${done}/${total} done` : `${done} done`}
              </Text>
              <Text style={{ color: "#ddd", fontSize: 16 }}>
                {total ? `${Math.max(0, total - done)} pending` : downloading ? "Counting tracks…" : "Total unknown"}
              </Text>
            </View>
            {!!counts?.archived && (
              <Text style={{ color: "#bbb", marginTop: 6 }}>
                {counts.saved} new · {counts.archived} previously downloaded
              </Text>
            )}
          </View>
        )}
        {downloading && (
          <View style={{ marginTop: 20 }}>
            <Text style={{ color: "#b7f46d" }}>
              Track progress: {progress.toFixed(1)}%
            </Text>

            <View
              style={{
                height: 8,
                backgroundColor: "#303234",
                borderRadius: 10,
                marginTop: 10,
                overflow: "hidden",
              }}
            >
              <View
                style={{
                  width: `${progress}%`,
                  height: "100%",
                  backgroundColor: "#b7f46d",
                  borderRadius: 10,
                }}
              />
            </View>

            <Text
              style={{
                color: "#999999",
                marginTop: 8,
              }}
            >
              ETA: {eta >= 0 ? `${eta} seconds` : "Calculating"}
            </Text>
          </View>
        )}

      </View>

      <View style={styles.card}>
        <View style={styles.logHeader}>
          <Text style={styles.label}>Activity logs</Text>

          <TouchableOpacity onPress={() => setLogs([])}>
            <Text style={styles.clearButton}>Clear</Text>
          </TouchableOpacity>
        </View>

        <ScrollView
          style={styles.logContainer}
          nestedScrollEnabled
        >
          {logs.map((log, index) => (
            <Text
              key={index}
              style={[
                styles.logText,
                log.includes("[ERROR]") && {
                  color: "#ff6b6b",
                },
              ]}
            >
              {log}
            </Text>
          ))}
        </ScrollView>
      </View>
    </ScrollView>
  );
}

const styles = StyleSheet.create({
  container: {
    flex: 1,
    backgroundColor: "#101113",
  },
  content: {
    padding: 22,
    paddingTop: 55,
    paddingBottom: 40,
  },
  appName: {
    color: "#b7f46d",
    fontSize: 24,
    fontWeight: "bold",
    marginBottom: 35,
  },
  heading: {
    color: "#ffffff",
    fontSize: 38,
    fontWeight: "bold",
  },
  accentHeading: {
    color: "#b7f46d",
    fontSize: 38,
    fontWeight: "bold",
  },
  subtitle: {
    color: "#999999",
    fontSize: 15,
    marginTop: 8,
    marginBottom: 25,
  },
  card: {
    backgroundColor: "#202224",
    borderRadius: 18,
    padding: 18,
    marginBottom: 18,
  },
  label: {
    color: "#ffffff",
    fontSize: 16,
    fontWeight: "600",
    marginBottom: 12,
  },
  input: {
    backgroundColor: "#141517",
    borderWidth: 1,
    borderColor: "#414345",
    borderRadius: 10,
    color: "#ffffff",
    padding: 14,
    fontSize: 15,
    marginBottom: 22,
  },
  qualityRow: {
    flexDirection: "row",
    gap: 8,
    marginBottom: 22,
  },
  qualityButton: {
    flex: 1,
    backgroundColor: "#303234",
    paddingVertical: 12,
    borderRadius: 8,
    alignItems: "center",
  },
  selectedQuality: {
    backgroundColor: "#b7f46d",
  },
  qualityText: {
    color: "#ffffff",
    fontSize: 13,
  },
  selectedText: {
    color: "#101113",
    fontWeight: "bold",
  },
  downloadButton: {
    backgroundColor: "#b7f46d",
    padding: 17,
    borderRadius: 12,
    alignItems: "center",
  },
  downloadText: {
    color: "#101113",
    fontSize: 16,
    fontWeight: "bold",
  },
  logHeader: {
    flexDirection: "row",
    justifyContent: "space-between",
  },
  clearButton: {
    color: "#999999",
  },
  logContainer: {
    backgroundColor: "#141517",
    padding: 12,
    borderRadius: 8,
    minHeight: 100,
    maxHeight: 250,
  },
  logText: {
    color: "#b7f46d",
    fontFamily: "monospace",
    fontSize: 12,
    marginBottom: 6,
  },
});

export default HomeScreen;
