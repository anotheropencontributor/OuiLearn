# Installer OuiLearn

OuiLearn est gratuit et fonctionne sans connexion. Chaque version se trouve sur la [page des versions](https://github.com/anotheropencontributor/OuiLearn/releases), de la plus récente à la plus ancienne, et celle à installer porte la mention **Latest**. Sous **Assets**, en bas de chaque version, il y a un fichier par système, accompagné d’un fichier `.sha256` qui sert à vérifier le téléchargement.

Ce guide existe aussi [en anglais](INSTALL.md).

## Que faut-il installer ?

| Votre appareil | À installer |
| --- | --- |
| Téléphone ou tablette Android (Android 8.0 ou plus récent) | `OuiLearn-Android-vX.Y.Z.apk`, le plus simple pour commencer (voir [Depuis le fichier .apk](#depuis-le-fichier-apk)) |
| Android, avec les mises à jour | [Obtainium](https://github.com/ImranR98/Obtainium), recommandé, car il tient OuiLearn à jour (voir [Avec Obtainium](#avec-obtainium)) |
| Windows 10 ou 11 | Le [Microsoft Store](https://apps.microsoft.com/detail/9NLR0GPDM2P5), recommandé, car il met OuiLearn à jour automatiquement (voir [Depuis le Microsoft Store](#depuis-le-microsoft-store)) |
| Windows 10 ou 11, sans le Microsoft Store | `OuiLearn-Windows-vX.Y.Z.msi` pour l’installer, ou un `.zip` portable pour l’utiliser sans installation (voir [Depuis le fichier téléchargé](#depuis-le-fichier-téléchargé) et [Les versions portables](#les-versions-portables)) |
| Mac avec puce Apple (M1 ou plus récent) et macOS 11 ou plus récent | `OuiLearn-macOS-vX.Y.Z-arm64.dmg` (voir [macOS](#macos)) |
| Linux, toute distribution avec Flatpak | `OuiLearn-Linux-vX.Y.Z.flatpak` |
| Debian 13, Ubuntu 24.04, Linux Mint 22 ou plus récent | `OuiLearn-Linux-vX.Y.Z-amd64.deb` |
| Fedora | `OuiLearn-Linux-vX.Y.Z-x86_64.rpm` |

Certains fichiers ne servent pas à installer l’application :

- `StoreUpload-OuiLearn-GooglePlay-vX.Y.Z.aab` sert à publier l’application sur Google Play. Un téléphone ne peut pas l’installer.
- `StoreUpload-OuiLearn-MicrosoftStore-vX.Y.Z.msix` sert à la publier sur le Microsoft Store. Windows ne l’installe pas depuis le fichier.
- `StoreUpload-OuiLearn-iOS-vX.Y.Z.ipa` est l’application pour iPhone et iPad avant sa signature pour l’App Store. Aucun iPhone ni iPad ne peut l’installer.
- Les archives « Source code » contiennent le code, pas l’application.

Les Mac à processeur Intel ne sont pas pris en charge.

## Pourquoi votre système vous avertit

Windows et macOS préviennent avant d’ouvrir une application qui n’est pas signée avec un certificat de Microsoft ou d’Apple. Ces certificats sont payants chaque année, et OuiLearn n’en a pas. Sans certificat, le système ne peut pas savoir qui a fait l’application et vous demande de confirmer. L’avertissement ne signifie pas que le fichier pose problème. La copie du Microsoft Store est signée par Microsoft, et Windows l’installe donc sans avertissement. Android demande une seule fois l’autorisation d’installer des applications venues d’ailleurs que d’une boutique, et Flatpak comme les paquets Linux s’installent sans avertissement.

Chaque fichier est construit à partir du code source public par GitHub Actions, dans le [workflow de publication](../.github/workflows/release.yml), sans aucune retouche à la main. OuiLearn n’a pas d’accès à Internet, pas de publicité et aucun pistage ([politique de confidentialité](../PRIVACY.md), en anglais).

La rubrique [Vérifier le téléchargement](#vérifier-le-téléchargement-facultatif), à la fin de ce guide, explique comment vous assurer qu’un fichier est arrivé entier. Vous pouvez vous en passer.

## Android

### Depuis le fichier .apk

1. Sur le téléphone, ouvrez la page de la version et touchez le fichier `.apk` sous **Assets** pour le télécharger.
2. Ouvrez le fichier téléchargé, depuis le message de téléchargement du navigateur ou depuis l’application Fichiers.
3. La première fois, Android indique que le navigateur ou l’application Fichiers n’a pas le droit d’installer des applications inconnues. Touchez **Paramètres**, activez **Autoriser cette source**, puis revenez en arrière.
4. Touchez **Installer**. Si Google Play Protect propose d’analyser l’application, vous pouvez accepter.

Pour retirer cette autorisation au navigateur ou à l’application Fichiers, désactivez-la dans **Paramètres**, **Applis**, **Accès spéciaux des applis**, **Installation d’applis inconnues** ([aide de Google](https://support.google.com/pixelphone/answer/7391672?hl=fr)). Les noms des menus varient un peu selon le fabricant du téléphone.

Google prévoit d’exiger que les applications installées hors d’une boutique viennent d’un développeur enregistré, d’abord dans quelques pays, puis partout à partir de 2027 ([FAQ de Google](https://developer.android.com/developer-verification/guides/faq), en anglais). Si votre téléphone indique que OuiLearn vient d’un développeur non validé, l’[aide de Google](https://support.google.com/android/answer/17588095?hl=fr) décrit le réglage, à faire une seule fois, qui l’autorise.

### Avec Obtainium

[Obtainium](https://github.com/ImranR98/Obtainium) est une application gratuite et libre qui installe d’autres applications depuis leur page de versions et cherche leurs mises à jour. Elle prend sur GitHub le même fichier `.apk` que ci-dessus.

1. Sur le téléphone, ouvrez le [site d’Obtainium](https://obtainium.imranr.dev/), touchez **Download Universal APK** et installez le fichier.
2. Dans Obtainium, touchez **+ Ajouter** et collez `https://github.com/anotheropencontributor/OuiLearn` dans le premier champ.
3. Touchez le **+** à côté de l’adresse. Obtainium trouve la dernière version et ajoute OuiLearn à vos applications. Laissez les autres options telles quelles.
4. Si OuiLearn n’est pas encore installé, touchez **Installer** sur sa page. La première fois, Android vous demande d’autoriser Obtainium à installer des applications.

Si vous avez déjà installé OuiLearn depuis le fichier `.apk`, vous pouvez l’ajouter à Obtainium de la même façon. Obtainium met cette copie à jour et garde votre progression.

### Le premier lancement

OuiLearn s’ouvre sur la configuration, qui vous demande votre langue et votre niveau, vous apprend un premier mot, puis vous demande combien étudier chaque jour. Pour reprendre votre progression d’un autre appareil, choisissez **J’ai une sauvegarde** sur la première page ([Transférer votre progression](#transférer-votre-progression)).

<img src="images/install/android-first-run.png" width="300" alt="Premier écran de OuiLearn sur un téléphone : Bienvenue, avec la langue de l’interface, le français à apprendre et le bouton Continuer">

### Mettre à jour

Obtainium cherche les nouvelles versions plusieurs fois par jour. Sur Android 12 ou plus récent, il peut les installer automatiquement, une fois qu’il a lui-même installé ou mis à jour OuiLearn. Sinon, il vous prévient quand il y en a une, et vous touchez **Mettre à jour**.

Sans Obtainium, téléchargez le nouveau fichier `.apk` et installez-le de la même façon. Il remplace l’application et garde votre progression. Une fois par mois, OuiLearn vous rappelle de chercher une nouvelle version, sauf si vous désactivez ce rappel dans **Réglages**, **Général**.

Android n’installe une mise à jour que si elle est signée avec la même clé que l’application déjà installée ; une copie de OuiLearn venue d’ailleurs peut donc refuser de se mettre à jour. Dans ce cas, [exportez une sauvegarde](#transférer-votre-progression), désinstallez, installez la nouvelle copie et restaurez la sauvegarde.

### Où se trouve votre progression

Votre progression est conservée dans l’application, où les autres applications ne peuvent pas la lire. La désinstallation l’efface : exportez d’abord une sauvegarde.

### Désinstaller

Appuyez longuement sur l’icône de OuiLearn et choisissez **Désinstaller**, ou allez dans **Paramètres**, **Applis**, **OuiLearn**, **Désinstaller**.

## Windows

### Depuis le Microsoft Store

OuiLearn est sur le [Microsoft Store](https://apps.microsoft.com/detail/9NLR0GPDM2P5) pour Windows 10 (version 1809 ou plus récente) et Windows 11. Ouvrez cette page, ou cherchez OuiLearn dans l’application Microsoft Store, et choisissez **Obtenir**. Microsoft signe la copie du Store : elle s’installe sans avertissement, et le Store la met à jour.

Pour l’installer plutôt depuis un terminal avec winget :

```
winget install 9NLR0GPDM2P5 --source msstore
```

La première fois, winget vous demande d’accepter les conditions du Microsoft Store.

La copie du Store a sa propre progression, distincte de celle d’une copie installée avec le `.msi` ou d’une version portable en `.zip` : elles ne partagent ni cartes ni historique. Pour passer de l’une à l’autre, exportez une sauvegarde dans la copie que vous utilisiez et restaurez-la dans l’autre ([Transférer votre progression](#transférer-votre-progression)).

#### Où se trouve votre progression

La progression de la copie du Store se trouve dans `%LOCALAPPDATA%\Packages\OuiLearn.OuiLearn_efbhvh75cr4ta\LocalCache\Roaming\OuiLearn-Store`, et désinstaller OuiLearn la supprime. Après la configuration, cette copie propose une fois d’activer les sauvegardes automatiques, qui enregistrent une copie chaque jour dans le dossier de votre choix ; elles se trouvent aussi dans **Réglages**, **Sauvegardes et données**. Exportez une sauvegarde avant de désinstaller.

#### Désinstaller

Faites un clic droit sur OuiLearn dans le menu Démarrer et choisissez **Désinstaller**, ou passez par **Paramètres**, **Applications**, **Applications installées**.

### Depuis le fichier téléchargé

1. Téléchargez `OuiLearn-Windows-vX.Y.Z.msi`. Microsoft Edge peut retenir le téléchargement en indiquant que ce fichier est rarement téléchargé : ouvrez la liste des téléchargements (Ctrl J), choisissez **⋯** à côté du fichier et demandez à le conserver.
2. Ouvrez le fichier. Windows affiche une fenêtre bleue de Microsoft Defender SmartScreen indiquant que Windows a protégé votre ordinateur. Choisissez **Informations complémentaires** (ou **Plus d’infos**, selon la version de Windows), puis **Exécuter quand même**.
3. Le programme d’installation affiche la licence et demande où installer. OuiLearn s’installe pour votre compte seulement, sans droits d’administrateur, et ajoute une entrée au menu Démarrer et un raccourci sur le bureau.

À la première ouverture, OuiLearn commence par la configuration. **J’ai une sauvegarde** y reprend la progression d’un autre appareil ou d’une autre copie.

![Première fenêtre de OuiLearn sur un ordinateur : la configuration, avec la langue de l’interface et le français à apprendre](images/install/desktop-first-run.png)

Si Windows indique que l’application a été bloquée sans proposer **Exécuter quand même**, c’est que Smart App Control est activé. Il bloque toute application non signée et ne permet aucune exception pour une seule application ([FAQ de Microsoft](https://support.microsoft.com/fr-fr/topic/what-is-smart-app-control-285ea03d-fa88-4d56-882e-6698afdb7003)). Il se désactive dans l’application Sécurité Windows, à la rubrique du contrôle des applications et du navigateur ; c’est à vous de décider, car cela concerne toutes les applications.

Si OuiLearn est installé mais ne s’ouvre pas, le chemin de son dossier contient peut-être des lettres que la langue de Windows pour les anciens programmes ne connaît pas, par exemple un nom de compte vietnamien ou cyrillique sur un Windows en français. Installez-le de nouveau en choisissant un dossier comme `C:\OuiLearn`, ou prenez la copie du Microsoft Store. Cela vaut aussi pour le dossier de la version portable.

#### Les versions portables

Il y en a deux. C’est la même application : seule change la voix qui lit le français.

| Fichier | Voix |
| --- | --- |
| `OuiLearn-Windows-portable-vX.Y.Z.zip` | La voix française de Windows, à ajouter une fois dans les paramètres de Windows si vous ne l’avez pas. OuiLearn vous indique comment faire. C’est le téléchargement le plus léger. |
| `OuiLearn-Windows-portable-with-voice-vX.Y.Z.zip` | Siwis, une voix naturelle de France, est incluse : il n’y a rien à ajouter. **Voix**, dans **Réglages**, **Audio et son**, permet de passer à la voix française de Windows si vous en avez une. |

Décompressez le fichier où vous voulez, par exemple sur une clé USB, et ouvrez `OuiLearn.exe` dans le dossier `OuiLearn`. SmartScreen demande une fois confirmation de la même façon. Cette copie garde sa progression dans un dossier `data` à côté de `OuiLearn.exe`, séparé de celui d’une copie installée. Pour la mettre à jour, quittez OuiLearn et copiez le dossier `data` entier dans le nouveau dossier `OuiLearn`. C’est aussi ainsi que l’on passe d’une version portable à l’autre.

#### Mettre à jour

Téléchargez le nouveau fichier `.msi` et ouvrez-le. Il remplace la version installée et garde votre progression. SmartScreen peut redemander confirmation. L’installateur ne retient pas le dossier que vous aviez choisi : indiquez-le de nouveau.

#### Où se trouve votre progression

Votre progression se trouve dans `%APPDATA%\OuiLearn`. Tapez ce chemin dans la barre d’adresse de l’Explorateur de fichiers pour l’ouvrir.

#### Désinstaller

Dans **Paramètres**, **Applications**, **Applications installées**, choisissez **⋯** à côté de OuiLearn, puis **Désinstaller** (sous Windows 10 : **Applications et fonctionnalités**, OuiLearn, **Désinstaller**). Votre progression reste dans `%APPDATA%\OuiLearn` tant que vous ne supprimez pas ce dossier.

## macOS

1. Ouvrez `OuiLearn-macOS-vX.Y.Z-arm64.dmg` et faites glisser OuiLearn sur le dossier Applications, dans la fenêtre qui s’ouvre.
2. Ouvrez OuiLearn depuis Applications. macOS refuse de l’ouvrir, car Apple n’a pas pu vérifier qu’il ne contient pas de logiciel malveillant. Choisissez **Terminé**.
3. Ouvrez le menu Pomme, **Réglages Système**, **Confidentialité et sécurité**, puis faites défiler jusqu’à **Sécurité**. À côté du message indiquant que OuiLearn a été bloqué, choisissez **Ouvrir quand même**. Ce bouton reste affiché environ une heure après votre tentative d’ouverture.
4. Choisissez encore **Ouvrir quand même** dans la fenêtre qui suit, puis saisissez votre mot de passe de session.

OuiLearn s’ouvre alors, et s’ouvrira ensuite comme n’importe quelle autre application. Apple décrit ces étapes dans [Ouvrir une app Mac d’un développeur non identifié](https://support.apple.com/fr-fr/guide/mac-help/mh40616/mac) et [Ouvrir des apps en toute sécurité sur votre Mac](https://support.apple.com/fr-fr/102445). Depuis macOS 15 Sequoia, cliquer sur l’app en maintenant la touche Contrôle puis choisir **Ouvrir** ne suffit plus : il faut passer par les Réglages Système.

Si macOS indique que OuiLearn « est endommagé et ne peut pas être ouvert », le téléchargement est abîmé : téléchargez-le à nouveau. Pour vous assurer que la nouvelle copie est entière, voyez [Vérifier le téléchargement](#vérifier-le-téléchargement-facultatif).

Si vous avez activé les rappels et qu’aucun ne s’affiche, macOS les retient peut-être. Comme OuiLearn n’est pas signé, il les envoie par l’intermédiaire d’Éditeur de script, une app fournie avec macOS. Sur certains Mac, ils ne s’affichent qu’une fois cette app autorisée : ouvrez **Réglages Système**, **Notifications**, **Éditeur de script** et activez **Autoriser les notifications**. Si Éditeur de script n’est pas dans la liste, ouvrez-le une fois, collez `display notification "Bonjour"` et choisissez **Exécuter**.

### Mettre à jour

Ouvrez le nouveau fichier `.dmg`, faites glisser OuiLearn sur Applications et choisissez **Remplacer**. Votre progression est conservée. macOS peut redemander confirmation de la même façon.

### Où se trouve votre progression

Votre progression se trouve dans `~/Library/Application Support/OuiLearn`. Dans le Finder, choisissez **Aller**, **Aller au dossier** et collez ce chemin pour l’ouvrir.

### Désinstaller

Faites glisser OuiLearn depuis Applications vers la Corbeille. Votre progression reste tant que vous ne supprimez pas le dossier ci-dessus.

## Linux

### Flatpak

OuiLearn n’est pas sur Flathub : le chercher là-bas ou dans une logithèque ne donne rien. Installez plutôt le fichier `.flatpak` téléchargé depuis la page de la version. Il fonctionne sur toute distribution qui a Flatpak ([instructions pour chaque distribution](https://flatpak.org/setup/), en anglais).

L’application s’appuie sur le runtime Freedesktop, qui vient de Flathub. La première commande ci-dessous ajoute Flathub comme source, qui ne sert que pour ce runtime, et ne fait rien s’il est déjà là. La seconde installe OuiLearn à partir du fichier et, la première fois, propose aussi d’installer le runtime. Dans un terminal, depuis le dossier de téléchargement :

```sh
flatpak remote-add --user --if-not-exists flathub https://dl.flathub.org/repo/flathub.flatpakrepo
flatpak install --user ./OuiLearn-Linux-vX.Y.Z.flatpak
```

Remplacez ce nom par celui du fichier téléchargé.

Sur beaucoup de bureaux, ouvrir le fichier `.flatpak` lance plutôt la logithèque, qui propose de l’installer. OuiLearn apparaît ensuite dans le menu des applications, ou se lance avec `flatpak run io.github.anotheropencontributor.ouilearn`.

Le Flatpak ne voit que les fichiers de votre dossier personnel. Pour restaurer une sauvegarde depuis une clé USB, copiez-la d’abord dans ce dossier.

#### Mettre à jour

Installez le nouveau fichier `.flatpak` avec la même commande. Il remplace l’ancienne version et garde votre progression. `flatpak update` ne trouve pas les nouvelles versions, car le fichier n’est relié à aucun dépôt.

#### Où se trouve votre progression

Votre progression se trouve dans `~/.var/app/io.github.anotheropencontributor.ouilearn/data/ouilearn`.

#### Désinstaller

Si vous utilisez **Démarrer avec l’ordinateur**, désactivez-le d’abord dans **Réglages**, **Général**.

`flatpak uninstall --user io.github.anotheropencontributor.ouilearn` retire l’application et garde votre progression ; ajoutez `--delete-data` pour effacer aussi votre progression.

### Paquets Debian, Ubuntu et Fedora

Le paquet `.deb` demande Debian 13, Ubuntu 24.04, Linux Mint 22 ou une version plus récente ; sur une version plus ancienne, utilisez le Flatpak. Les deux paquets sont destinés aux PC 64 bits, s’installent dans `/opt/ouilearn` et ajoutent OuiLearn au menu des applications :

```sh
sudo apt install ./OuiLearn-Linux-*-amd64.deb     # Debian, Ubuntu, Linux Mint
sudo dnf install ./OuiLearn-Linux-*-x86_64.rpm    # Fedora
```

Discover, la logithèque de KDE, indique « Accès total » et « Peut accéder à la totalité du système » pour tous les paquets de ce type, car un `.deb` ou un `.rpm` n’est pas isolé du reste du système (dans un bac à sable). Une fois installé, OuiLearn s’exécute avec les droits de votre propre compte, pas comme administrateur, et n’établit aucune connexion réseau. Si vous préférez une application isolée, prenez le [Flatpak](#flatpak) : il ne voit que les fichiers de votre dossier personnel et n’a pas accès au réseau.

Sous Ubuntu 24.04 et Linux Mint 22, un défaut de la méthode de saisie du système (IBus 1.5.29) peut faire disparaître le ^ et le ¨ tapés avant une lettre, dans OuiLearn comme dans d’autres applications Java. Les boutons d’accents sous chaque champ fonctionnent toujours. Pour retrouver ces touches, lancez OuiLearn avec `XMODIFIERS=@im=none /opt/ouilearn/bin/OuiLearn`.

#### Mettre à jour

Il n’y a pas de dépôt apt ou dnf ; installez donc le nouveau fichier avec la même commande. Votre progression est conservée.

Sous Fedora, une mise à jour vers la version 1.1.0 ou une version antérieure retirait OuiLearn du menu des applications. Cette commande l’y remet : `sudo xdg-desktop-menu install /opt/ouilearn/lib/ouilearn-OuiLearn.desktop`. Sous KDE Plasma, `kbuildsycoca6` l’affiche ensuite aussitôt.

#### Où se trouve votre progression

Votre progression se trouve dans `~/.local/share/ouilearn`.

#### Désinstaller

`sudo apt remove ouilearn` ou `sudo dnf remove ouilearn`. Votre progression reste tant que vous ne supprimez pas le dossier ci-dessus. Si **Démarrer avec l’ordinateur** était activé, le fichier `~/.config/autostart/ouilearn.desktop` reste aussi. Il ne fait rien sans OuiLearn, et vous pouvez le supprimer.

## Transférer votre progression

Il n’y a pas de synchronisation entre appareils, mais une sauvegarde transporte votre progression, votre historique, vos notes, vos propres cartes et vos réglages. Quelques petites choses restent sur l’ancien appareil, comme la langue de l’application et l’endroit où vous en êtes dans vos lectures.

1. Sur l’ancien appareil, choisissez **Réglages**, **Sauvegardes et données**, **Exporter une sauvegarde**.
2. Copiez le fichier sur le nouvel appareil.
3. Si vous venez d’y installer OuiLearn, choisissez **J’ai une sauvegarde** sur sa première page. Sinon, choisissez **Réglages**, **Sauvegardes et données**, **Restaurer une sauvegarde**.

Sur un ordinateur, vous pouvez aussi double-cliquer sur le fichier. OuiLearn demande alors confirmation avant de remplacer quoi que ce soit. Avec une version portable, faites un clic droit sur le fichier, choisissez **Ouvrir avec**, puis `OuiLearn.exe`.

Cela fonctionne entre téléphones et ordinateurs, dans les deux sens. Il faut sur le nouvel appareil la même version de OuiLearn ou une version plus récente. La restauration remplace la progression de l’appareil sur lequel vous restaurez et garde les notes que la sauvegarde ne contient pas. OuiLearn enregistre d’abord une copie de ce qui est remplacé, et **Revenir à la progression d’avant une restauration**, dans **Sauvegardes et données**, permet de la retrouver. Pour ne transférer que vos notes, choisissez plutôt **Récupérer les notes d’une sauvegarde**.

## Après une mise à jour

La version 2.0.0 a changé certaines choses de place. Si vous utilisiez déjà OuiLearn, une page intitulée **Ce qui a changé de place** s’ouvre une fois et indique où les trouver. Vous pouvez la relire dans **Réglages**, **Aide et à propos**.

Une ancienne version de OuiLearn ne peut pas ouvrir une progression enregistrée par une version plus récente. Sur un ordinateur, une page vous le signale alors. Installez la dernière version, et vous retrouverez votre progression. Si vous pensez revenir en arrière, exportez une sauvegarde avant la mise à jour.

Si une page indique qu’il n’y a plus de place sur votre appareil ou que votre disque est plein, il manque à OuiLearn les 20 Mo environ dont il a besoin pour ouvrir votre progression. Rien n’est perdu. Libérez de l’espace et choisissez **Réessayer**, mais ne désinstallez pas l’application et n’effacez pas ses données, car cela peut supprimer votre progression.

Si une page indique qu’il est impossible d’ouvrir votre progression, le fichier qui la contient est endommagé. OuiLearn ne l’a pas supprimé. Commencez par **Réessayer**. Si cela ne change rien, la page indique ce qui est encore lisible. **Continuer avec cette progression** vous permet de reprendre à partir de là. S’il manque beaucoup de choses et que vous avez une sauvegarde récente, utilisez plutôt **Choisir une sauvegarde**. OuiLearn conserve le fichier endommagé, dont le nom est alors `ouilearn-damaged-` suivi de la date. Sur un ordinateur, il reste dans le même dossier que votre progression.

Sur un ordinateur, OuiLearn peut aussi indiquer qu’il n’a pas accès à son dossier, par exemple parce qu’il a été lancé une fois avec `sudo`. Redonnez à votre compte les droits sur ce dossier, puis choisissez **Réessayer**. Il se peut aussi qu’un autre programme, comme un logiciel de sauvegarde, utilise les fichiers à ce moment-là. Dans ce cas, attendez qu’il ait terminé.

## Vérifier le téléchargement (facultatif)

Cette étape n’est pas nécessaire pour installer OuiLearn. Elle est utile quand une installation échoue ou qu’un fichier semble abîmé, et ne demande qu’une commande dans un terminal.

Chaque fichier a un fichier `.sha256` qui contient sa somme de contrôle. Téléchargez les deux dans le même dossier, puis comparez-les :

- Linux : `sha256sum -c OuiLearn-Linux-*.flatpak.sha256` (avec le nom du fichier téléchargé) affiche `OK`.
- macOS, dans le Terminal : `shasum -a 256 -c OuiLearn-macOS-*.dmg.sha256` affiche `OK`.
- Windows, dans PowerShell, depuis le dossier de téléchargement : `(Get-FileHash .\OuiLearn-Windows-vX.Y.Z.msi).Hash -eq (Get-Content .\OuiLearn-Windows-vX.Y.Z.msi.sha256).Split(' ')[0]`, avec le nom de votre fichier, affiche `True`.

Si la vérification échoue, téléchargez à nouveau le fichier. La somme de contrôle vient de la même page que le fichier : elle repère un téléchargement abîmé ou incomplet.

### Vérifier qui a fait le fichier

À partir de la version 2.1.0, GitHub conserve aussi une preuve signée que chaque fichier a été construit par le workflow de publication de OuiLearn, à partir du code source public. Pour vérifier un fichier, il faut [l’outil en ligne de commande de GitHub](https://cli.github.com), connecté à un compte GitHub, quel qu’il soit :

`gh attestation verify OuiLearn-Windows-vX.Y.Z.msi --repo anotheropencontributor/OuiLearn`

Avec le nom de votre fichier, la commande indique que la vérification a réussi ou qu’aucune preuve n’a été trouvée. Elle est la même sur tous les systèmes.

L’application Android est aussi signée avec la clé de OuiLearn, la même pour toutes les versions. Android le vérifie avant chaque mise à jour. Pour une première installation, vous pouvez le vérifier avec `apksigner verify --print-certs OuiLearn-Android-vX.Y.Z.apk`, un outil du SDK Android. Le SHA-256 du certificat est :

`937dcb7169a29c9f835032d92b0918844458218db953bd106a7ba7936f9a7801`

## En savoir plus sur l’application de bureau

Ses raccourcis clavier, son icône dans la zone de notification et le reste sont décrits dans [DESKTOP.md](DESKTOP.md) (en anglais).
