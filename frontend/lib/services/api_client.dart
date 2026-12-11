import 'dart:convert';
import 'package:http/http.dart' as http;

class ApiException implements Exception {
  const ApiException({
    required this.statusCode,
    required this.message,
    this.validationErrors = const {},
  });

  final int statusCode;
  final String message;
  final Map<String, String> validationErrors;

  @override
  String toString() {
    if (validationErrors.isEmpty) {
      return message;
    }
    final details = validationErrors.entries
        .map((e) => '${e.key}: ${e.value}')
        .join('; ');
    return '$message ($details)';
  }
}

class ApiClient {
  ApiClient({
    required this.baseUrl,
    http.Client? httpClient,
  }) : _httpClient = httpClient ?? http.Client();

  final String baseUrl;
  final http.Client _httpClient;

  String? accessToken;
  int? activeOrganizationId;

  Uri _buildUri(String path, [Map<String, String>? queryParams]) {
    final normalizedBase = baseUrl.endsWith('/')
        ? baseUrl.substring(0, baseUrl.length - 1)
        : baseUrl;
    final uri = Uri.parse('$normalizedBase$path');
    if (queryParams == null || queryParams.isEmpty) {
      return uri;
    }
    return uri.replace(queryParameters: queryParams);
  }

  Map<String, String> _buildHeaders({bool includeOrganization = false}) {
    final headers = <String, String>{
      'Content-Type': 'application/json',
      'Accept': 'application/json',
    };
    if (accessToken != null && accessToken!.isNotEmpty) {
      headers['Authorization'] = 'Bearer $accessToken';
    }
    if (includeOrganization && activeOrganizationId != null) {
      headers['X-Organization-Id'] = activeOrganizationId.toString();
    }
    return headers;
  }

  Future<dynamic> get(
    String path, {
    Map<String, String>? queryParams,
    bool includeOrganization = false,
  }) async {
    final response = await _httpClient.get(
      _buildUri(path, queryParams),
      headers: _buildHeaders(includeOrganization: includeOrganization),
    );
    return _decodeResponse(response);
  }

  Future<dynamic> post(
    String path, {
    Object? body,
    Map<String, String>? queryParams,
    bool includeOrganization = false,
  }) async {
    final response = await _httpClient.post(
      _buildUri(path, queryParams),
      headers: _buildHeaders(includeOrganization: includeOrganization),
      body: body == null ? null : jsonEncode(body),
    );
    return _decodeResponse(response);
  }

  Future<dynamic> patch(
    String path, {
    Object? body,
    Map<String, String>? queryParams,
    bool includeOrganization = false,
  }) async {
    final response = await _httpClient.patch(
      _buildUri(path, queryParams),
      headers: _buildHeaders(includeOrganization: includeOrganization),
      body: body == null ? null : jsonEncode(body),
    );
    return _decodeResponse(response);
  }

  Future<dynamic> put(
    String path, {
    Object? body,
    Map<String, String>? queryParams,
    bool includeOrganization = false,
  }) async {
    final response = await _httpClient.put(
      _buildUri(path, queryParams),
      headers: _buildHeaders(includeOrganization: includeOrganization),
      body: body == null ? null : jsonEncode(body),
    );
    return _decodeResponse(response);
  }

  dynamic _decodeResponse(http.Response response) {
    final raw = response.body;
    dynamic decoded;
    if (raw.isNotEmpty) {
      try {
        decoded = jsonDecode(raw);
      } catch (_) {
        decoded = raw;
      }
    }

    if (response.statusCode >= 200 && response.statusCode < 300) {
      return decoded;
    }

    if (decoded is Map<String, dynamic>) {
      final rawValidation =
          decoded['validationErrors'] as Map<String, dynamic>? ?? const {};
      final validationErrors = rawValidation.map(
        (key, value) => MapEntry(key, value.toString()),
      );
      throw ApiException(
        statusCode: response.statusCode,
        message: decoded['message'] as String? ??
            'Request failed (${response.statusCode})',
        validationErrors: validationErrors,
      );
    }

    throw ApiException(
      statusCode: response.statusCode,
      message: 'Request failed with status ${response.statusCode}',
    );
  }
}
