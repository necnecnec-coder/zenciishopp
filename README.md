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

## LuckPerms
Varsayilan olarak herkes `/shop` ve `/sell` kullanir, `/shopeditor` sadece op.

    /lp group admin permission set zencii.shop.admin true
    /lp group vip permission set zencii.shop.bonus.10 true
    /lp group default permission set zencii.shop.sell false

Satis bonusu en fazla %25 olur.

## Fiyatlar
`shop.yml` alis fiyatlari, `prices.yml` satis fiyatlari. Dosyayi elle degistirirsen sunucuyu yeniden baslat.
