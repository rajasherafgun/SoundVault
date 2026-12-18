/* Run only in a disposable, clean checkout after npm ci. */
const fs = require("node:fs");
const { execFileSync } = require("node:child_process");
const assert = require("node:assert/strict");
const read = file => fs.readFileSync(file, "utf8");
const write = (file, data) => fs.writeFileSync(file, data);
assert(!fs.existsSync("android"), "Use a fresh checkout without a generated android directory");
const config = JSON.parse(read("app.json"));
const app = config.expo;
app.android.package = "io.github.rajasherafgun.soundvault";
app.android.versionCode = 1;
app.android.allowBackup = false;
app.android.blockedPermissions = [
  "android.permission.SYSTEM_ALERT_WINDOW",
  "android.permission.VIBRATE",
  "android.permission.READ_EXTERNAL_STORAGE",
];
app.scheme = "soundvault-fdroid";
app.updates = { enabled: false };
delete app.extra.eas;
write("app.json", JSON.stringify(config, null, 2));
const pkg = JSON.parse(read("package.json"));
pkg.expo = { autolinking: { android: { exclude: [
  "expo-dev-client", "expo-dev-launcher", "expo-dev-menu", "expo-dev-menu-interface",
] } } };
write("package.json", JSON.stringify(pkg, null, 2));
execFileSync(process.execPath, ["node_modules/expo/bin/cli", "prebuild", "--no-install", "--platform", "android"], {
  stdio: "inherit", env: { ...process.env, CI: "1", EXPO_OFFLINE: "1", EXPO_NO_TELEMETRY: "1" },
});
fs.appendFileSync("android/gradle.properties", "\nsoundVaultFdroid=true\n");
const gradle = "android/app/build.gradle";
const original = read(gradle);
const unsigned = original.replace(/signingConfig signingConfigs\.debug/g, "");
assert.notEqual(original, unsigned, "Review the template signing configuration");
write(gradle, unsigned);
const manifest = "android/app/src/main/AndroidManifest.xml";
const xml = read(manifest);
const legacy = xml.replace(/(android:name="android\.permission\.WRITE_EXTERNAL_STORAGE"[^>]*android:maxSdkVersion=")32"/g, '$128"');
assert(legacy.includes('android.permission.WRITE_EXTERNAL_STORAGE" android:maxSdkVersion="28"'));
write(manifest, legacy);
