# Painted Biomes (Forge 1.20.1) – v0.2.0

Oyun içinde biyom/kara-deniz boyayıp, dünyayı ona göre oluşturan mod. Yapıları (köy, tapınak, antik şehir…)
Minecraft kendi üretir. Biomes O' Plenty gibi modların biyomları otomatik listelenir.

## Derleme
GitHub: projeyi repoya yükle (.github klasörü dahil) → Actions > build > `painted-biomes-jar` indir.
Yerel: JDK 17 + Gradle 8.1.1, `gradle build` → build/libs/paintedbiomes-0.2.0.jar

## Kullanım
1. Jar'ı mods/ klasörüne koy (BoP vb. ile birlikte).
2. Ana menüde (ya da Yeni Dünya ekranında) sol üstteki **✎ Harita Boyayıcı** butonu.
3. Boya: Biyom katmanı = tek tek biyom, Kara/Deniz katmanı = sadece kıyı şeklini çiz (gerisi otomatik).
   "Oto önizle" ile otomatik dağıtımın sonucunu gör. **Kaydet**.
4. Yeni Dünya > Dünya Tipi > **Boyanmış Dünya** > oluştur.
5. Harita dünya merkezine (0,0) ortalanır; harita dışı okyanus olur.

Öneri: Seçenekler > Video > GUI Ölçeği = 2 (arayüz sığsın).
Kayıtlar: oyun klasörü/paintedbiomes/ (map.json, project.json). Harita dünya klasörüne kopyalanır.

## Sınırlar
- Henüz derlenip denenmedi.
- Başka bir mod continentalness/arazi üretimini değiştiriyorsa (Terralith vb.) uyumsuz olabilir.
- Mod biyomları jar'lardan taranır; tür tahmini isimden yapılır (ocean/river… = deniz).
- Yapı sıklığı ayarı oyun içinde henüz yok.
- Nehirler vanilla gürültüsünden gelir.
