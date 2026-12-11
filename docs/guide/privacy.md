# Privacy

LabTools keeps your data on your phone. It does not have an account, does not sync, and does not send anything to the developer or to anyone else.

## What is stored, and where
| Data | Where it is kept | How to remove it |
|---|---|---|
| Experiment log entries | A database on the phone | Delete entries in the log, or uninstall the app. |
| Settings | The app's own storage on the phone | **Reset to defaults** in Settings, or uninstall the app. |
| Favourites | The app's own storage on the phone | Tap a tool's star again to remove it, or uninstall the app. **Reset to defaults** does not clear favourites. |
| Presets (cell aliquot) | The app's own storage on the phone | Delete a preset in the cell aliquot tool, or uninstall the app. |
| Compound library, saved antibodies, buffer recipes, cell lines, assay runs | A database on the phone | Delete a compound, antibody or recipe from its tool ("Delete compound", "Delete saved antibody", "Delete recipe"). Uninstalling the app removes everything. |

On the iPhone app, settings and presets are kept in the app's own preferences on the phone.

## What the app can reach
- **No internet permission.** The app's Android manifest asks for no network access, so it cannot send or receive data over the internet on its own. The iPhone app declares that it does not track you and collects no data types.
- **No account and no analytics.** The app does not ask you to sign in, and does not include any analytics or crash-reporting service.

## When data leaves the phone
Only when you choose to:
- **Share** and **Export** open the Android share sheet with a file or text. What happens next depends on the app you send it to.
- **Copy** puts text on the clipboard.

Export files are written to the app's cache folder, and handed to the share sheet through Android's file sharing. Android clears the cache over time.

## Phone backups
The Android app allows the phone's own backup to include its data, so a backup of your phone can include the log and settings. That backup is made by Android, not by LabTools. If you do not want the log in your backup, turn off backup for the app in your phone's backup settings, or delete the entries you do not need.

## Personal information
The app does not ask for your name, your institution or your email address. The log keeps what you save, as plain text on the phone, so keep personal details out of any name you give a preset or a compound.
