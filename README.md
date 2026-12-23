# TudyChat

Sohbette oyuncu isimlerine tıklama/üzerine gelme aksiyonu ve `@oyuncu` bahsetme (mention) bildirimi sağlayan hafif sohbet eklentisi.

## Öne Çıkan Özellikler

- Sohbette oyuncu adına tıklayınca özelleştirilebilir komut önerisi (varsayılan `/msg <oyuncu> `)
- Üzerine gelince özelleştirilebilir hover açıklaması (`config.yml` üzerinden düzenlenebilir)
- `@oyuncu` ile bahsetme: ActionBar bildirimi ve ses efekti
- `/mentiontoggle` ile bahsetme bildirimlerini açıp kapatma (SQLite kalıcı depolama)
- EssentialsXChat ve TudySettings ile tam uyumlu çalışma

## Komutlar

| Komut | Türkçe Alias | Açıklama |
| :--- | :--- | :--- |
| `/mentiontoggle` | `/bahsetme` | Bahsetme bildirimlerini açar veya kapatır |
| `/tudychat reload` | `—` | Yapılandırma ve mesaj dosyalarını yeniler |

## Yetkiler (Permissions)

| Yetki | Varsayılan | Açıklama |
| :--- | :---: | :--- |
| `tudychat.admin` | `op` | Eklenti yapılandırmasını yenileme yetkisi |

## Kurulum

### Gereksinimler
- Paper 26.4.1+ & Java 25
- EssentialsXChat (opsiyonel)

### Adımlar
1. En güncel `TudyChat-1.0.jar` dosyasını [Releases](https://github.com/TudyProjects/TudyChat/releases/latest) sayfasından indirin.
2. İndirdiğiniz `.jar` dosyasını sunucunuzun `plugins/` klasörüne atın.
3. Sunucuyu başlatın; `plugins/TudyChat/` altında yapılandırma ve veri dosyaları otomatik oluşturulur.
4. `config.yml` üzerinden ayarları ve isteğe bağlı `auto-update: true` otomatik güncelleme seçeneğini düzenleyin.

---
**Geliştirici:** `tudy314` · **Seri:** [TudyProjects](https://github.com/TudyProjects)
