part of receive_sharing_intent;

class SharedMediaFile {
  /// Shared file path, url or the text
  /// NOTE. All files are copied to a temp cache folder
  final String path;

  /// Video thumbnail
  final String? thumbnail;

  /// Video duration in milliseconds
  final int? duration;

  /// Shared media type
  final SharedMediaType type;

  /// Mime type of the file.
  /// i.e. image/jpeg, video/mp4, text/plain
  final String? mimeType;

  /// Post message iOS ONLY
  final String? message;

  /// Whether `path` points at a file copied into the app's cache. Text, URLs,
  /// mailto addresses and unreadable items are not files.
  final bool? isFile;

  SharedMediaFile({
    required this.path,
    required this.type,
    this.thumbnail,
    this.duration,
    this.mimeType,
    this.message,
    this.isFile,
  });

  SharedMediaFile.fromMap(Map<String, dynamic> json)
      : path = json['path'],
        thumbnail = json['thumbnail'],
        duration = json['duration'],
        type = SharedMediaType.fromValue(json['type']),
        mimeType = json['mimeType'],
        message = json['message'],
        isFile = json['isFile'];

  Map<String, dynamic> toMap() {
    return {
      'path': path,
      'type': type.value,
      'thumbnail': thumbnail,
      'duration': duration,
      'mimeType': mimeType,
      'message': message,
      'isFile': isFile,
    };
  }
}

enum SharedMediaType {
  image('image'),
  video('video'),
  text('text'),
  file('file'),
  url('url'),
  pdf('pdf'),
  contact('contact'),
  calendar('calendar'),
  calendarText('calendarText'),
  vcalendar('vcalendar'),
  mailto('mailto'),
  unreadable('unreadable');

  final String value;

  const SharedMediaType(this.value);

  static SharedMediaType fromValue(String value) {
    return SharedMediaType.values.firstWhere((e) => e.value == value);
  }
}