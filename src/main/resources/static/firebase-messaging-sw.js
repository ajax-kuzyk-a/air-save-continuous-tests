/* global firebase */
importScripts("/firebase-config.js");
importScripts("https://www.gstatic.com/firebasejs/10.13.2/firebase-app-compat.js");
importScripts("https://www.gstatic.com/firebasejs/10.13.2/firebase-messaging-compat.js");

firebase.initializeApp(self.FIREBASE_CONFIG);
const messaging = firebase.messaging();

const channel = new BroadcastChannel("fcm-push");

messaging.onBackgroundMessage((payload) => {
    console.log("[sw] background push received", payload);
    channel.postMessage({ type: "FCM_BG", payload });
});