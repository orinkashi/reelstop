import 'package:flutter/material.dart';
import 'package:just_audio/just_audio.dart';

import 'db.dart';
import 'track.dart';

void main() => runApp(const MusicApp());

class MusicApp extends StatelessWidget {
  const MusicApp({super.key});

  @override
  Widget build(BuildContext context) {
    return MaterialApp(
      title: 'Ma musique',
      debugShowCheckedModeBanner: false,
      theme: ThemeData(
        brightness: Brightness.dark,
        colorSchemeSeed: Colors.green,
        useMaterial3: true,
      ),
      home: const PlayerScreen(),
    );
  }
}

class PlayerScreen extends StatefulWidget {
  const PlayerScreen({super.key});

  @override
  State<PlayerScreen> createState() => _PlayerScreenState();
}

class _PlayerScreenState extends State<PlayerScreen> {
  final AudioPlayer _player = AudioPlayer();

  final List<Track> _tracks = [];
  bool _loadingList = true;

  int? _current; // index dyal qsi7a li khdama daba

  @override
  void initState() {
    super.initState();
    _loadTracks();
    // Ila w9e3 mochkil wast lecture (lien t9te3, connexion...)
    _player.playbackEventStream.listen(
      (_) {},
      onError: (Object e, StackTrace st) {
        _showMessage('Mochkil f lecture: lien ma bqach khdam.');
      },
    );
  }

  @override
  void dispose() {
    _player.dispose();
    super.dispose();
  }

  Future<void> _loadTracks() async {
    try {
      final tracks = await TrackDb.instance.all();
      if (!mounted) return;
      setState(() {
        _tracks
          ..clear()
          ..addAll(tracks);
        _loadingList = false;
      });
    } catch (_) {
      if (!mounted) return;
      setState(() => _loadingList = false);
      _showMessage('Ma 9dertch n7ell la base de données.');
    }
  }

  void _showMessage(String text) {
    if (!mounted) return;
    ScaffoldMessenger.of(context)
      ..hideCurrentSnackBar()
      ..showSnackBar(SnackBar(content: Text(text)));
  }

  Future<void> _playTrack(int index) async {
    // Nfs qsi7a: play / pause / 3awed mn lwel
    if (_current == index) {
      final state = _player.playerState;
      if (state.processingState == ProcessingState.completed) {
        await _player.seek(Duration.zero);
        _player.play();
      } else if (state.playing) {
        await _player.pause();
      } else {
        _player.play();
      }
      return;
    }

    // Qsi7a jdida
    setState(() => _current = index);
    try {
      await _player.setUrl(_tracks[index].url);
      _player.play(); // ma ndirouch await: katsala ghir mlli tw9ef
    } on PlayerInterruptedException {
      // User bdel qsi7a 9bel ma tcharja: normal
      return;
    } catch (_) {
      if (!mounted) return;
      setState(() => _current = null);
      _showMessage('Ma 9dertch nqra had lien. T2ekked bli mp3 direct.');
    }
  }

  Future<void> _openAddDialog() async {
    final track = await showDialog<Track>(
      context: context,
      builder: (_) => const AddTrackDialog(),
    );
    if (track == null) return;
    try {
      final saved = await TrackDb.instance.insert(track);
      if (!mounted) return;
      setState(() => _tracks.add(saved));
      _showMessage('Tzadat: ${saved.title}');
    } catch (_) {
      _showMessage('Ma t-sauvegardatch, 3awed jerreb.');
    }
  }

  void _removeTrack(int index) {
    final removed = _tracks[index];
    final wasCurrent = _current == index;
    setState(() {
      _tracks.removeAt(index);
      if (wasCurrent) {
        _current = null;
      } else if (_current != null && index < _current!) {
        _current = _current! - 1;
      }
    });
    if (wasCurrent) _player.stop();
    final id = removed.id;
    if (id != null) {
      TrackDb.instance.delete(id).catchError((Object _) {
        _showMessage('Ma tmes7atch mn database.');
      });
    }
  }

  @override
  Widget build(BuildContext context) {
    return Scaffold(
      appBar: AppBar(title: const Text('Ma musique')),
      floatingActionButton: FloatingActionButton(
        onPressed: _openAddDialog,
        tooltip: 'Zid lien',
        child: const Icon(Icons.add),
      ),
      body: _loadingList
          ? const Center(child: CircularProgressIndicator())
          : _tracks.isEmpty
          ? const Center(child: Text('Ma kayn 7ta lien. Brek 3la + bach tzid.'))
          : ListView.builder(
              padding: const EdgeInsets.only(bottom: 88),
              itemCount: _tracks.length,
              itemBuilder: (context, i) {
                final t = _tracks[i];
                return Dismissible(
                  key: ValueKey(t.id),
                  direction: DismissDirection.endToStart,
                  background: Container(
                    color: Colors.red,
                    alignment: Alignment.centerRight,
                    padding: const EdgeInsets.only(right: 20),
                    child: const Icon(Icons.delete),
                  ),
                  onDismissed: (_) => _removeTrack(i),
                  child: ListTile(
                    leading: const Icon(Icons.music_note),
                    title: Text(t.title,
                        maxLines: 1, overflow: TextOverflow.ellipsis),
                    subtitle: Text(t.artist,
                        maxLines: 1, overflow: TextOverflow.ellipsis),
                    selected: i == _current,
                    trailing: i == _current
                        ? PlayStateIcon(player: _player)
                        : const Icon(Icons.play_arrow),
                    onTap: () => _playTrack(i),
                  ),
                );
              },
            ),
      bottomNavigationBar: _current == null
          ? null
          : MiniPlayer(
              player: _player,
              track: _tracks[_current!],
              onToggle: () => _playTrack(_current!),
            ),
    );
  }
}

/// Icone li katbeddel: loading / pause / play / replay.
class PlayStateIcon extends StatelessWidget {
  const PlayStateIcon({super.key, required this.player});

  final AudioPlayer player;

  @override
  Widget build(BuildContext context) {
    return StreamBuilder<PlayerState>(
      stream: player.playerStateStream,
      builder: (context, snap) {
        final state = snap.data;
        final ps = state?.processingState;
        if (ps == ProcessingState.loading || ps == ProcessingState.buffering) {
          return const SizedBox(
            width: 24,
            height: 24,
            child: CircularProgressIndicator(strokeWidth: 2),
          );
        }
        if (ps == ProcessingState.completed) return const Icon(Icons.replay);
        return Icon(state?.playing == true ? Icons.pause : Icons.play_arrow);
      },
    );
  }
}

/// Player sghir lta7t: smiya + play/pause + barre dyal lwe9t.
class MiniPlayer extends StatelessWidget {
  const MiniPlayer({
    super.key,
    required this.player,
    required this.track,
    required this.onToggle,
  });

  final AudioPlayer player;
  final Track track;
  final VoidCallback onToggle;

  @override
  Widget build(BuildContext context) {
    final scheme = Theme.of(context).colorScheme;
    return Material(
      elevation: 8,
      color: scheme.surfaceContainerHigh,
      child: SafeArea(
        top: false,
        child: Padding(
          padding: const EdgeInsets.fromLTRB(16, 8, 8, 4),
          child: Column(
            mainAxisSize: MainAxisSize.min,
            children: [
              Row(
                children: [
                  Expanded(
                    child: Column(
                      crossAxisAlignment: CrossAxisAlignment.start,
                      children: [
                        Text(track.title,
                            maxLines: 1,
                            overflow: TextOverflow.ellipsis,
                            style: const TextStyle(fontWeight: FontWeight.bold)),
                        Text(track.artist,
                            maxLines: 1,
                            overflow: TextOverflow.ellipsis,
                            style: Theme.of(context).textTheme.bodySmall),
                      ],
                    ),
                  ),
                  IconButton(
                    onPressed: onToggle,
                    icon: PlayStateIcon(player: player),
                  ),
                ],
              ),
              StreamBuilder<Duration>(
                stream: player.positionStream,
                builder: (context, snap) {
                  final pos = snap.data ?? Duration.zero;
                  final total = player.duration ?? Duration.zero;
                  final max = total.inMilliseconds.toDouble();
                  final value = pos.inMilliseconds
                      .clamp(0, total.inMilliseconds)
                      .toDouble();
                  return Row(
                    children: [
                      Text(_fmt(pos)),
                      Expanded(
                        child: Slider(
                          value: max > 0 ? value : 0,
                          max: max > 0 ? max : 1,
                          onChanged: max > 0
                              ? (v) =>
                                  player.seek(Duration(milliseconds: v.round()))
                              : null,
                        ),
                      ),
                      Text(_fmt(total)),
                    ],
                  );
                },
              ),
            ],
          ),
        ),
      ),
    );
  }
}

String _fmt(Duration d) {
  final m = d.inMinutes;
  final s = d.inSeconds.remainder(60).toString().padLeft(2, '0');
  return '$m:$s';
}

/// Fenêtre "Zid qsi7a": lien + titre + artiste.
class AddTrackDialog extends StatefulWidget {
  const AddTrackDialog({super.key});

  @override
  State<AddTrackDialog> createState() => _AddTrackDialogState();
}

class _AddTrackDialogState extends State<AddTrackDialog> {
  final _formKey = GlobalKey<FormState>();
  final _url = TextEditingController();
  final _title = TextEditingController();
  final _artist = TextEditingController();

  @override
  void dispose() {
    _url.dispose();
    _title.dispose();
    _artist.dispose();
    super.dispose();
  }

  String? _validateUrl(String? v) {
    final uri = Uri.tryParse((v ?? '').trim());
    final ok = uri != null &&
        (uri.scheme == 'http' || uri.scheme == 'https') &&
        uri.host.isNotEmpty;
    return ok ? null : 'Lien ghalat (khasso ybda b https://)';
  }

  void _submit() {
    if (!_formKey.currentState!.validate()) return;
    final artist = _artist.text.trim();
    Navigator.pop(
      context,
      Track(
        title: _title.text.trim(),
        artist: artist.isEmpty ? 'Inconnu' : artist,
        url: _url.text.trim(),
      ),
    );
  }

  @override
  Widget build(BuildContext context) {
    return AlertDialog(
      title: const Text('Zid qsi7a'),
      content: Form(
        key: _formKey,
        child: SingleChildScrollView(
          child: Column(
            mainAxisSize: MainAxisSize.min,
            children: [
              TextFormField(
                controller: _url,
                keyboardType: TextInputType.url,
                decoration: const InputDecoration(labelText: 'Lien MP3'),
                validator: _validateUrl,
              ),
              const SizedBox(height: 12),
              TextFormField(
                controller: _title,
                decoration: const InputDecoration(labelText: 'Titre'),
                validator: (v) =>
                    (v == null || v.trim().isEmpty) ? 'Kteb smiya' : null,
              ),
              const SizedBox(height: 12),
              TextFormField(
                controller: _artist,
                decoration:
                    const InputDecoration(labelText: 'Artiste (optionnel)'),
                onFieldSubmitted: (_) => _submit(),
              ),
            ],
          ),
        ),
      ),
      actions: [
        TextButton(
          onPressed: () => Navigator.pop(context),
          child: const Text('Annuler'),
        ),
        FilledButton(onPressed: _submit, child: const Text('Zid')),
      ],
    );
  }
}
