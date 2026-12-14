# Orcraft Streaming — Android

🌐 **Site officiel :** [https://streaming.orcraft.net](https://streaming.orcraft.net)

**Client Android de streaming faible latence basé sur [Moonlight Android](https://github.com/moonlight-stream/moonlight-android), conçu pour fonctionner avec [Orcraft Host](https://github.com/OrsonYT/Orcraft-Host).**

---

## 📦 Écosystème Orcraft

| Projet | Plateforme | Dépôt GitHub | Basé sur |
| :--- | :--- | :--- | :--- |
| **Orcraft Host** | Serveur hôte (Windows) | [`OrsonYT/Orcraft-Host`](https://github.com/OrsonYT/Orcraft-Host) | [LizardByte / Sunshine](https://github.com/LizardByte/Sunshine) |
| **Orcraft Streaming Desktop** | Windows, macOS, Linux | [`OrsonYT/Orcraft-Streaming-Desktop`](https://github.com/OrsonYT/Orcraft-Streaming-Desktop) | [Moonlight PC (`moonlight-qt`)](https://github.com/moonlight-stream/moonlight-qt) |
| **Orcraft Streaming Android** *(ce dépôt)* | Android | [`OrsonYT/Orcraft-Streaming-Android`](https://github.com/OrsonYT/Orcraft-Streaming-Android) | [Moonlight Android](https://github.com/moonlight-stream/moonlight-android) |
| **Orcraft Streaming iOS** | iOS / iPadOS | [`OrsonYT/Orcraft-Streaming-iOS`](https://github.com/OrsonYT/Orcraft-Streaming-iOS) | [Moonlight iOS](https://github.com/moonlight-stream/moonlight-ios) |

---

## ✨ Nouveautés & Changements dans Orcraft Streaming Android

Par rapport à Moonlight Android officiel, **Orcraft Streaming Android** ajoute :

### 👆 Trois modes tactiles sélectionnables (dont le vrai Tactile natif Windows)
Disponibles dans les paramètres de l'application (avec migration automatique des anciens réglages) **et** modifiables en direct depuis la pilule en haut à droite du Menu Rapide :
- **Trackpad** : conserve le fonctionnement trackpad classique.
- **Souris directe** : simule un clic souris exactement à l'endroit touché.
- **Tactile natif Windows** : transmet de véritables interactions tactiles à Windows via ses API natives (`LiSendTouchEvent` + `libvirtualhid` côté hôte), avec prise en charge complète du **multitouch**, du **zoom (pincement)**, des **gestes tactiles** et des **indicateurs visuels tactiles Windows**.

### ⌨️ Clavier tactile Windows 11 automatique et instantané (avec Orcraft Host)
- Option dédiée dans les paramètres et dans le Menu Rapide (*Clavier visuel Windows en mode tactile*, activée par défaut).
- En mode **Tactile natif**, demande automatiquement à **Orcraft Host** (`/orcraft/touchkeyboard`) d'activer le clavier tactile Windows 11 à l'appui sur un champ texte (effet instantané grâce à la notification WNF côté hôte).
- Se désactive et restaure automatiquement le réglage Windows dès que tu passes en Trackpad/Souris directe, désactives l'option, te déconnectes ou fermes Orcraft Host.

### ⚡ Menu Rapide (Quick Menu) & Statistiques live
- **Bouton circulaire flottant** permanent en haut de l'écran avec le **logo Moonlight** pour ouvrir le menu rapide.
- **Pilule de mode tactile** en haut à droite pour basculer instantanément entre *Trackpad*, *Souris directe* et *Tactile natif*.
- **Statistiques en temps réel** en haut à gauche (statut de connexion, FPS, latence, bande passante).
- **Barre d'actions rapide responsive** avec icônes vectorielles dédiées (défilement horizontal sur petits écrans et panneaux adaptés à toutes les largeurs) :
  - **Raccourcis Windows enrichis & Presse-papiers** (touche Windows, `Alt+Tab`, `Ctrl+Alt+Suppr`, `Win+L`, `Ctrl+C`, `Ctrl+V`, `Win+E`, Gestionnaire des tâches + boutons **Presse-papiers → PC** et **PC → Appareil**)
  - **Contrôleur virtuel** (afficher/masquer la manette virtuelle à l'écran)
  - **Clavier** & **Réglages rapides** (bitrate, clavier tactile Windows)
  - **Redémarrer le streaming**
  - **Quitter le streaming** et **Éteindre le PC hôte**

### 🔄 Animations fluides de démarrage et de redémarrage
- **Redémarrage du streaming** : capture la dernière image du bureau (`PixelCopy`, sans le menu), l'affiche figée avec un **effet de flou** et une **icône animée** (*Redémarrage du streaming…*) puis relance proprement le stream.
- **Connexion au PC** : animation de démarrage centrée sur fond sombre lors de la sélection d'un PC.

### 🖥️ Résolution & Mise à l'échelle Windows (DPI) automatiques par appareil
- Nouveau réglage **Mise à l'échelle Windows (Orcraft Host)** dans les paramètres **et** dans le Menu Rapide (`Par défaut`, `100%` à `300%`).
- Envoyé de façon synchrone avant le lancement du stream pour appliquer la résolution choisie (si supportée) et la mise à l'échelle DPI sur l'écran actif Windows, avec restauration automatique en quittant.

### 🎨 Cartes PC modernes, Fonds d'écran & Spécifications matérielles
- **Cartes PC 16:10 inspirées de Windows App** : fond d'écran arrondi, dégradé sombre, badge de statut en haut à gauche et **barre lumineuse verte** en dessous lorsque le PC est connecté.
- **Fonds d'écran & nom personnalisables** : 6 fonds d'écran intégrés + **import d'image personnalisée** et **renommage du PC** via appui long sur une carte.
- **Spécifications matérielles automatiques** (CPU / GPU dédié) reçues directement depuis **Orcraft Host** (`<OrcraftSpecs>`).
- **Menu Applications modernisé** : cartes arrondies, bandeau d'en-tête avec nom/specs du PC et **barre de recherche**, **carte « Desktop » avec le fond d'écran du PC** (*Bureau Windows*), badge vert **En cours**, et **épinglage en favoris (★)** par appui long.
- **Logo anneau Orcraft** : intégré sur l'icône de l'application Android (adaptative et classique) et sur le bouton circulaire flottant du Menu Rapide.

---

## 🛠️ Compilation

1. Installer **Android Studio** et l'**Android NDK**.
2. Cloner le dépôt avec ses sous-modules :
   ```bash
   git clone --recursive https://github.com/OrsonYT/Orcraft-Streaming-Android.git
   ```
3. Créer `local.properties` à la racine avec le chemin vers ton SDK/NDK, puis compiler l'APK via Android Studio ou Gradle (`./gradlew assembleDebug`).

---

## 🙏 Remerciements & Crédits

Un immense merci aux auteurs originaux et à tous les contributeurs open-source :

- **[Moonlight Game Streaming](https://moonlight-stream.org/) et tous les [contributeurs de `moonlight-android`](https://github.com/moonlight-stream/moonlight-android/graphs/contributors)** :
  - [Cameron Gutman](https://github.com/cgutman)
  - [Diego Waxemberg](https://github.com/dwaxemberg)
  - [Aaron Neyer](https://github.com/Aaronneyer)
  - [Andrew Hennessy](https://github.com/yetanothername)
  - Et l'ensemble de la communauté Moonlight.
- **[LizardByte / Sunshine](https://github.com/LizardByte/Sunshine) et ses [contributeurs](https://github.com/LizardByte/Sunshine/graphs/contributors)** pour le serveur hôte et le support tactile natif Windows.

## 📄 Licence

Ce projet est distribué sous licence **GPL-3.0**, conformément à Moonlight Android. Voir [LICENSE](LICENSE).
