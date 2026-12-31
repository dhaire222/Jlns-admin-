# دليل نشر خادم Agora Token المجاني (JLNS Track)

## تنبيه أمني مهم
- **ممنوع** وضع `AGORA_APP_CERTIFICATE` داخل كود تطبيق أندرويد أو داخل `.env.example` أو داخل Git.
- يوضع فقط في **أسرار الخادم (Server Secrets)**، والتطبيق يطلب Token مؤقتاً (صالح لمدة ساعة = 3600 ثانية) قبل كل مكالمة.

---

## الخيار 1: Cloudflare Worker (مجاني بالكامل — موصى به)

1. ثبّت Wrangler (مرة واحدة):
   ```bash
   npm install -g wrangler
   wrangler login
   ```
2. انتقل لمجلد العامل وانشر الأسرار بأمان:
   ```bash
   cd agora-token-worker
   npx wrangler secret put AGORA_APP_ID
   # أدخل: f2415bc1ce7f4ab78a8001931fa9fec3

   npx wrangler secret put AGORA_APP_CERTIFICATE
   # أدخل App Certificate الخاص بمشروعك من Agora Console (Enable Primary Certificate)

   npx wrangler secret put FIREBASE_PROJECT_ID
   # أدخل project_id الموجود في app/google-services.json
   ```
3. انشر الـ Worker:
   ```bash
   npx wrangler deploy
   ```
4. انسخ الرابط الناتج (مثال: `https://jlsn-agora-token.YOUR-SUBDOMAIN.workers.dev/token`) وضعه في `app/build.gradle.kts` ضمن:
   ```kotlin
   buildConfigField("String", "TOKEN_SERVER_URL", "\"https://jlsn-agora-token.YOUR-SUBDOMAIN.workers.dev/token\"")
   ```

---

## الخيار 2: Firebase Cloud Function (`generateAgoraToken`)

الدالة جاهزة بالفعل داخل `functions/src/index.ts` وتعتمد فقط على `crypto` و `zlib` المدمجين في Node.js (دون حزم خارجية إضافية).

```bash
firebase functions:secrets:set AGORA_APP_ID
firebase functions:secrets:set AGORA_APP_CERTIFICATE
firebase deploy --only functions:generateAgoraToken
```

---

## قواعد Firestore المطلوبة لجدول المكالمات `calls/{callId}` (لنسخها يدوياً)
لم يتم تعديل ملف `firestore.rules` التزاماً بقيود المشروع. أضف هذه القاعدة داخل `match /databases/{database}/documents { ... }`:

```rules
match /calls/{callId} {
  function isCallMember(data) {
    return request.auth != null && (
      data.callerId == request.auth.uid ||
      data.receiverId == request.auth.uid ||
      (data.participants is list && request.auth.uid in data.participants) ||
      (data.scope == 'team' && data.teamId is string &&
        exists(/databases/$(database)/documents/users/$(request.auth.uid)) &&
        get(/databases/$(database)/documents/users/$(request.auth.uid)).data.team == data.teamId)
    );
  }

  function isNotAdminCallTarget(data) {
    return data.receiverId != 'O1MrBd5ctxecoX97JUuzkwgQjrX2' &&
      (!(data.participants is list) || !('O1MrBd5ctxecoX97JUuzkwgQjrX2' in data.participants));
  }

  allow read: if request.auth != null &&
    request.auth.uid != 'O1MrBd5ctxecoX97JUuzkwgQjrX2' &&
    isCallMember(resource.data);

  allow create: if request.auth != null &&
    request.auth.uid != 'O1MrBd5ctxecoX97JUuzkwgQjrX2' &&
    request.resource.data.callerId == request.auth.uid &&
    request.resource.data.status == 'ringing' &&
    request.resource.data.scope in ['direct', 'group', 'team'] &&
    request.resource.data.type in ['audio', 'video'] &&
    isNotAdminCallTarget(request.resource.data);

  allow update: if request.auth != null &&
    request.auth.uid != 'O1MrBd5ctxecoX97JUuzkwgQjrX2' &&
    isCallMember(resource.data) &&
    isNotAdminCallTarget(request.resource.data);

  allow delete: if false;
}
```
