import 'package:path/path.dart' as p;
import 'package:sqflite/sqflite.dart';

import 'track.dart';

/// Database SQLite dakhel téléphone: lqsayed ma kaytmes7ouch mlli tsedd app.
class TrackDb {
  TrackDb._();
  static final TrackDb instance = TrackDb._();

  Database? _db;

  Future<Database> get _database async => _db ??= await _open();

  Future<Database> _open() async {
    final path = p.join(await getDatabasesPath(), 'music_app.db');
    return openDatabase(
      path,
      version: 1,
      onCreate: (db, version) async {
        await db.execute('''
          CREATE TABLE tracks (
            id INTEGER PRIMARY KEY AUTOINCREMENT,
            title TEXT NOT NULL,
            artist TEXT NOT NULL,
            url TEXT NOT NULL,
            cover_url TEXT
          )
        ''');
        // Qsi7a dyal test, ghir f lmerra lowla
        await db.insert(
          'tracks',
          const Track(
            title: 'SoundHelix Song 1',
            artist: 'Test',
            url: 'https://www.soundhelix.com/examples/mp3/SoundHelix-Song-1.mp3',
          ).toMap(),
        );
      },
    );
  }

  Future<List<Track>> all() async {
    final db = await _database;
    final rows = await db.query('tracks', orderBy: 'id ASC');
    return rows.map(Track.fromMap).toList();
  }

  Future<Track> insert(Track track) async {
    final db = await _database;
    final id = await db.insert('tracks', track.toMap());
    return track.withId(id);
  }

  Future<void> delete(int id) async {
    final db = await _database;
    await db.delete('tracks', where: 'id = ?', whereArgs: [id]);
  }
}
