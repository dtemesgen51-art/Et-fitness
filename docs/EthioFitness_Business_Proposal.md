# EthioFitness — Confidential Business Proposal

> **Classification:** Confidential • Protected Copy Stored in App Vault (AES-256-GCM)  
> **Location:** Addis Ababa, Ethiopia  
> **Official Channel:** [@Ethiofitnesset](https://t.me/Ethiofitnesset)  
> **Note:** Ready to paste or import directly into **Google Docs**.

---

## 1. Executive Summary

**EthioFitness** is a mobile-first health, nutrition, and guided training application engineered specifically for Ethiopian users. Unlike generic international fitness apps, EthioFitness natively understands Ethiopian cuisine (Enjera, Shiro, Doro Wat, Beyaynetu, Firfir, Kitfo), supports **English, Amharic (አማርኛ), and Afaan Oromoo**, operates smoothly **offline**, and integrates directly with **Telebirr** verification workflows and a paid local **Sponsor Marketplace**.

---

## 2. Market Opportunity

- **Rising Smartphone & Digital Payment Adoption:** Telebirr and mobile banking have lowered friction for recurring digital subscriptions in Ethiopia.
- **Unmet Local Nutrition Need:** Global calorie trackers lack accurate Ethiopian dish breakdowns, gram-level portion guidance, and budget-tier meal prep recommendations.
- **Low-Friction Gym & Home Training:** Clear **3D anatomical and no-talking follow-along videos** remove language barriers so members can train anywhere with confidence.

---

## 3. Product Architecture & Core Features

| Pillar | Capability |
| :--- | :--- |
| **Multilingual UI** | Full localized experience across English, Amharic, and Afaan Oromoo. |
| **Nutrition & Food Scanner** | CameraX-powered Ethiopian dish recognition, calorie/macro breakdowns, and budget-adapted daily meal plans. |
| **Verified 3D Video Library** | 12 curated YouTube 3D anatomical and no-talking workout demonstrations behind a strict member paywall (thumbnails & playback locked until verified). |
| **Home Experience** | Clean, low-scroll executive layout featuring a hero greeting, live 2×2 KPI grid, and a 3-row expandable menu. |
| **Offline-First Persistence** | Firestore offline caching keeps workouts, daily logs, and meal plans accessible during intermittent connectivity. |
| **Paid Sponsor Marketplace** | Local gyms, nutrition shops, and sportswear brands advertise directly inside the app with clickable HTTPS website links. |

---

## 4. Revenue Model (ETB)

### Member Subscriptions
- **Economy Plan:** `100 ETB / month` • `1,000 ETB / year`
- **Premium Plan:** `300 ETB / month` • `3,200 ETB / year`

### Paid Business Sponsorships
- **Featured Sponsor Placement:** `1,500 ETB / month`
- Includes business name, headline offer, location/address, phone, optional HTTPS website link, and Admin-verified placement in both the Home Sponsored Strip and Profile Marketplace.

---

## 5. Payment & Verification Operations

1. Members and sponsors transfer funds via **Telebirr** (`0923242922` — Meseret Alem).
2. **Mandatory Receipt Upload:** Submission buttons remain locked until a payment screenshot is attached.
3. **Admin Dashboard Queue:** Receipts persist directly inside the restricted **Super-Admin Dashboard** (`danitem077@gmail.com`) with full-screen zoom inspection, approval/rejection actions, and monthly/annual revenue charts.
4. **Optional Fast-Track:** Users can optionally share their receipt to **@Ethiofitnesset** on Telegram.
5. **Smart Renewal Windows:** Active members see zero nagging subscribe CTAs until entering the final 10 days (amber reminder) or 5 days (urgent reminder).

---

## 6. Security & Privacy Posture

- **AES-256-GCM Encrypted Vault:** Sensitive medical notes, alarms, and the in-app copy of this proposal are encrypted at rest using Android Keystore.
- **Role-Restricted Admin Access:** Protected by authenticated owner email verification and salted SHA-256 passcode gating.
- **Zero-Permission Media Selection:** Uses Android system pickers for receipts and meal images (Google Play policy compliant).
- **Hardened Startup & R8 Rules:** Defensive initialization protects release builds from resource shrinking and device-specific Keystore/WebView edge cases.

---

## 7. Roadmap

- **Phase 1 (Completed):** Native Android app, trilingual UI, offline Firestore, mandatory Telebirr receipt verification, paid sponsors, Super-Admin income analytics, verified 3D workout library, encrypted proposal vault.
- **Phase 2 (Next 90 Days):** Google Play production rollout, onboarding 20+ Addis Ababa gym & wellness sponsors, automated Telebirr gateway/webhook reconciliation.
- **Phase 3 (Months 4–12):** Corporate wellness packages, certified trainer marketplace, expansion to Hawassa, Bahir Dar, Adama, and Mekelle.

---

## 8. Illustrative Unit Economics *(Assumptions Only — Not Actuals)*

- **Scenario A (Conservative — 250 paid members + 10 sponsors):** ~65,000 ETB / month gross revenue.
- **Scenario B (Growth — 1,000 paid members split 50/50 + 20 sponsors):** ~230,000 ETB / month gross revenue.
- **Primary Variable Costs:** Cloud/Firestore & AI inference usage, verification operations, partner acquisition.

---

## 9. Next Steps for Google Docs

To open this proposal as a live **Google Doc**:
1. Open the **Business Proposal Vault** inside the EthioFitness app (Profile or Admin tab), unlock with your owner passcode, and tap **Copy for Docs** or **Export / Share → Google Docs**.
2. Or copy `/docs/EthioFitness_Business_Proposal.md` directly into [docs.google.com](https://docs.google.com).
