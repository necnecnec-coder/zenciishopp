# ZenciiShop

Purpur 1.21.11 market plugini. Vault ve bir ekonomi plugini (ZenciiEssentials veya EssentialsX) gerekir.

## Komutlar
- `/shop` (`/market`) - market
- `/sell` (`/sat`) - satis ekrani; `/sell el`, `/sell hepsi onayla`
- `/shopeditor` - duzenleyici (op veya `zencii.shop.admin`)

## Kurulum
Actions sekmesinden **ZenciiShop** dosyasini indir, `ZenciiShop.jar`'i `plugins` klasorune koy.

## ZenciiGUI menusune eklemek
`plugins/ZenciiGUI/config.yml` > `ana-menu.butonlar` altina:

    market: {slot: 34, esya: GOLD_INGOT, isim: "<gold>Market", aciklama: ["<gray>Marketi ac"], komut: "shop"}

## Fiyatlar
`shop.yml` alis fiyatlari, `prices.yml` satis fiyatlari. Dosyayi elle degistirirsen sunucuyu yeniden baslat.
