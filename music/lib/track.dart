/// Qsi7a wa7da: smiya, artiste, lien w cover (optionnel).
class Track {
  const Track({
    this.id,
    required this.title,
    required this.artist,
    required this.url,
    this.coverUrl,
  });

  final int? id; // null 9bel ma ttsejjel f database
  final String title;
  final String artist;
  final String url;
  final String? coverUrl;

  Map<String, Object?> toMap() => {
        'title': title,
        'artist': artist,
        'url': url,
        'cover_url': coverUrl,
      };

  factory Track.fromMap(Map<String, Object?> m) => Track(
        id: m['id'] as int?,
        title: m['title'] as String,
        artist: m['artist'] as String,
        url: m['url'] as String,
        coverUrl: m['cover_url'] as String?,
      );

  Track withId(int newId) => Track(
        id: newId,
        title: title,
        artist: artist,
        url: url,
        coverUrl: coverUrl,
      );
}
