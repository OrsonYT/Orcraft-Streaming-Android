# Orcraft Streaming — Android

**Client Android de streaming faible latence basé sur [Moonlight Android](https://github.com/moonlight-stream/moonlight-android), conçu pour fonctionner avec [Orcraft Host](https://github.com/OrsonYT/Sunshine).**

---

## 📦 Écosystème Orcraft

| Projet | Plateforme | Dépôt GitHub | Basé sur |
| :--- | :--- | :--- | :--- |
| **Orcraft Host** | Serveur hôte (Windows) | [`OrsonYT/Sunshine`](https://github.com/OrsonYT/Sunshine) | [LizardByte / Sunshine](https://github.com/LizardByte/Sunshine) |
| **Orcraft Streaming Desktop** | Windows, macOS, Linux | [`OrsonYT/moonlight-qt`](https://github.com/OrsonYT/moonlight-qt) | [Moonlight PC (`moonlight-qt`)](https://github.com/moonlight-stream/moonlight-qt) |
| **Orcraft Streaming Android** | Android | [`OrsonYT/moonlight-android`](https://github.com/OrsonYT/moonlight-android) | [Moonlight Android](https://github.com/moonlight-stream/moonlight-android) |
| **Orcraft Streaming iOS** | iOS / iPadOS | [`OrsonYT/moonlight-ios`](https://github.com/OrsonYT/moonlight-ios) | [Moonlight iOS](https://github.com/moonlight-stream/moonlight-ios) |

---

## ✨ Nouveautés & Changements dans Orcraft Streaming Android

Par rapport à Moonlight Android officiel, **Orcraft Streaming Android** ajoute :

### 👆 Trois modes tactiles sélectionnables
Disponibles dans les paramètres et directement en live depuis le menu rapide (avec migration automatique des anciens réglages) :
- **Trackpad** : conserve le fonctionnement trackpad classique.
- **Souris directe** : simule un clic souris à l'endroit touché.
- **Tactile natif** : envoie de véritables événements tactiles Windows via les API natives (`LiSendTouchEvent` + `libvirtualhid` côté hôte), avec prise en charge complète du **multitouch**, du **zoom (pincement)**, des **gestes** et des **indicateurs tactiles Windows**.

### ⌨️ Clavier tactile Windows 11 automatique (avec Orcraft Host)
- Option dédiée dans les paramètres et dans le menu rapide (*Clavier visuel Windows en mode tactile*, activée par défaut).
- En mode **Tactile natif**, demande automatiquement à **Orcraft Host** d'activer le clavier tactile Windows 11 à l'appui sur un champ texte, puis le désactive automatiquement dès que tu changes de mode, coupes l'option ou quittes le stream.

### ⚡ Menu Rapide (Quick Menu) & Animations
- **Bouton circulaire flottant** permanent en haut de l'écran (logo Moonlight) pour ouvrir le menu rapide.
- **Sélecteur de mode tactile** (pilule en haut à droite) pour basculer instantanément entre *Trackpad*, *Souris directe* et *Tactile natif*.
- **Statistiques live** en haut à gauche (FPS, latence, bande passante, statut).
- **Barre d'actions rapide** avec icônes vectorielles dédiées :
  - **Raccourcis Windows** (menu dédié : `Win`, `Alt+Tab`, `Ctrl+Alt+Suppr`, Gestionnaire des tâches, etc.)
  - **Manette virtuelle** (affichage/masquage à la volée)
  - **Clavier** & **Réglages rapides** (bitrate, clavier tactile Windows)
  - **Redémarrer le streaming** (avec capture floutée de la dernière image + animation de redémarrage)
  - **Quitter le streaming** et **Éteindre le PC**
- **Animation de connexion** centrée lors du lancement d'un stream.

---

## 🛠️ Compilation

1. Installer **Android Studio** et l'**Android NDK**.
2. Cloner le dépôt avec ses sous-modules :
   ```bash
   git clone --recursive https://github.com/OrsonYT/moonlight-android.git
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
- **[LizardByte / Sunshine](https://github.com/LizardByte/Sunshine) et ses [contributeurs](https://github.com/LizardByte/Sunshine/graphs/contributors)** pour le serveur hôte et le support tactile natif.

## 📄 Licence

Ce projet est distribué sous licence **GPL-3.0**, conformément à Moonlight Android. Voir [LICENSE](LICENSE).
