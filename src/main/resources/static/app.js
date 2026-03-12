import {initializeApp} from "https://www.gstatic.com/firebasejs/10.13.2/firebase-app.js";
import {getMessaging, getToken, onMessage} from "https://www.gstatic.com/firebasejs/10.13.2/firebase-messaging.js";

function simplifyPayload(payload) {
    return {
        data: payload?.data ?? null,
        notification: payload?.notification ?? null,
        fcmOptions: payload?.fcmOptions ?? null,
        from: payload?.from ?? null,
        collapseKey: payload?.collapseKey ?? null,
        messageId: payload?.messageId ?? null
    };
}

function isActivatePush(payload) {
    try {
        const update = JSON.parse(payload?.data?.alarmStatusUpdate ?? "{}");
        return update.status === "ACTIVATE";
    } catch { return false; }
}

function storePushReceipt(via, payload) {
    console.log("[bot] push received via " + via, JSON.stringify(payload));
    if (!isActivatePush(payload)) {
        console.log("[bot] ignoring non-ACTIVATE push");
        return;
    }
    window.__pushReceipt = {
        receivedAt: Date.now(),
        via,
        payload: simplifyPayload(payload)
    };
}

async function main() {
    const firebaseConfig = window.FIREBASE_CONFIG;
    const vapidKey = window.FIREBASE_VAPID_KEY;
    if (!firebaseConfig || !vapidKey) throw new Error("Missing firebase config/vapid (served from /firebase-config.js)");

    const app = initializeApp(firebaseConfig);
    const messaging = getMessaging(app);

    await navigator.serviceWorker.register("/firebase-messaging-sw.js");

    if (Notification.permission !== "granted") {
        console.error("[bot] Notifications permission is not granted:", Notification.permission);
        return;
    }

    const swReg = await navigator.serviceWorker.ready;
    window.__fcmToken = await getToken(messaging, {vapidKey, serviceWorkerRegistration: swReg});
    console.log("[bot] FCM token acquired");

    // Foreground messages
    onMessage(messaging, (payload) => {
        storePushReceipt("foreground", payload);
    });

    // Background messages via BroadcastChannel from SW
    const channel = new BroadcastChannel("fcm-push");
    channel.onmessage = (evt) => {
        if (evt.data?.type !== "FCM_BG") return;
        storePushReceipt("background", evt.data.payload);
    };

    console.log("[bot] push handlers registered, waiting for messages");
}

main().catch(e => console.error("[bot] fatal:", e));