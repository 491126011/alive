import 'dart:convert';
import 'package:http/http.dart' as http;
import 'package:shared_preferences/shared_preferences.dart';
import 'package:encrypt/encrypt.dart' as enc;
import 'package:pointycastle/asymmetric/api.dart';

/// API 服务
/// 
/// 封装与后端的所有 HTTP 通信
class ApiService {
  /// API 基础地址
  static const String baseUrl = 'http://localhost:8080/api/v1';
  
  /// HTTP 超时时间
  static const Duration timeout = Duration(seconds: 30);
  
  /// 单例实例
  static final ApiService _instance = ApiService._internal();
  factory ApiService() => _instance;
  ApiService._internal();
  
  /// HTTP 客户端
  final http.Client _client = http.Client();
  
  /// 用户 ID
  int? _userId;
  
  /// 用户 Token
  String? _token;
  
  /// 全局配置缓存
  Map<String, dynamic>? _appConfig;

  /// RSA 公钥缓存
  String? _publicKeyString;

  /// 获取 RSA 公钥并加密密码
  Future<String> _encryptPassword(String password) async {
    final response = await _client.get(Uri.parse('$baseUrl/auth/public-key'));
    final json = jsonDecode(response.body);
    if (json['success'] == true) {
      _publicKeyString = json['data'];
    } else {
      throw ApiException('无法获取加密公钥');
    }

    // 使用 RSA 加密
    final publicKey = enc.RSAKeyParser().parse('-----BEGIN PUBLIC KEY-----\n$_publicKeyString\n-----END PUBLIC KEY-----') as RSAPublicKey;
    final encrypter = enc.Encrypter(enc.RSA(publicKey: publicKey));
    
    final encrypted = encrypter.encrypt(password);
    return encrypted.base64;
  }

  /// 设置登录信息并持久化
  Future<void> setAuth(String token, int userId) async {
    _token = token;
    _userId = userId;
    
    // 持久化存储
    final prefs = await SharedPreferences.getInstance();
    await prefs.setString('auth_token', token);
    await prefs.setInt('auth_user_id', userId);
  }
  
  /// 尝试自动登录
  Future<bool> tryAutoLogin() async {
    if (_token != null && _userId != null) return true;
    
    try {
      final prefs = await SharedPreferences.getInstance();
      final token = prefs.getString('auth_token');
      final userId = prefs.getInt('auth_user_id');
      
      if (token != null && userId != null) {
        _token = token;
        _userId = userId;
        return true;
      }
    } catch (e) {
      print('Auto login failed: $e');
    }
    return false;
  }
  
  /// 退出登录
  Future<void> logout() async {
    _token = null;
    _userId = null;
    _appConfig = null;
    _publicKeyString = null; // 清除公钥缓存
    
    final prefs = await SharedPreferences.getInstance();
    await prefs.remove('auth_token');
    await prefs.remove('auth_user_id');
  }
  
  /// 仅设置 ID (测试用)
  void setUserId(int userId) {
    _userId = userId;
  }
  
  /// 获取请求头 (包含 Token)
  Map<String, String> get _headers {
    final headers = {
      'Content-Type': 'application/json',
      'Accept': 'application/json',
    };
    if (_token != null) {
      headers['Authorization'] = 'Bearer $_token';
    }
    return headers;
  }
  
  // ========== 认证与配置 API ==========
  
  /// 用户登录
  Future<AuthResult> login(String phone, String password) async {
    final encryptedPhone = await _encryptPassword(phone);
    final encryptedPassword = await _encryptPassword(password);
    final response = await _client.post(
      Uri.parse('$baseUrl/auth/login'),
      headers: {'Content-Type': 'application/json'},
      body: jsonEncode({
        'phone': encryptedPhone,
        'password': encryptedPassword,
      }),
    ).timeout(timeout);
    
    final data = _handleResponse(response);
    final result = AuthResult.fromJson(data);
    setAuth(result.token, result.userId);
    return result;
  }
  
  /// 注册用户
  Future<void> register(String phone, String password, String email) async {
    final encryptedPhone = await _encryptPassword(phone);
    final encryptedPassword = await _encryptPassword(password);
    final response = await _client.post(
      Uri.parse('$baseUrl/auth/register'),
      headers: {'Content-Type': 'application/json'},
      body: jsonEncode({
        'phone': encryptedPhone,
        'password': encryptedPassword,
        'email': email,
      }),
    ).timeout(timeout);
    
    _handleResponse(response);
  }
  
  /// 获取全局配置 (UI文本等)
  Future<AppConfig> getAppConfig() async {
    // 拉取远程配置
    final response = await _client.get(
      Uri.parse('$baseUrl/config'),
      headers: _headers, // 允许带或不带 Token
    ).timeout(timeout);
    
    if (response.statusCode == 200) {
      final data = jsonDecode(response.body);
      _appConfig = data;
      return AppConfig.fromJson(data);
    } else {
      // 获取失败返回默认配置
      return AppConfig.defaults();
    }
  }

  // ========== 打卡相关 API ==========
  
  /// 手动打卡
  /// 
  /// @param deviceInfo 设备信息（可选）
  /// @return 打卡结果，包含下次截止时间
  Future<CheckInResult> checkIn({String? deviceInfo}) async {
    // 移除 userId 参数，改为从 Token 解析 (后端处理路径应为 /checkin)
    // 假设后端接口已适配为从 Token 获取 userId，或我们暂用 /checkin/me
    // 这里的 url 需要与后端匹配，假设后端拦截器将 userId 放入 request，Controller 直接使用
    // 为兼容旧接口路径 /checkin/{userId}，我们需要知道 userId
    // 实际项目中应改为 GET /checkin/me 或 POST /checkin
    
    // 临时方案：如果 _userId 未知，抛出异常；登录后会保存 _userId
    if (_token == null) {
      throw ApiException('请先登录');
    }
    
    final response = await _client.post(
      Uri.parse('$baseUrl/checkin'), // 建议后端改为此路径
      headers: _headers,
      body: jsonEncode({
        'deviceInfo': deviceInfo,
      }),
    ).timeout(timeout);
    
    if (response.statusCode == 200) {
      final data = jsonDecode(response.body);
      return CheckInResult.fromJson(data);
    } else if (response.statusCode == 401) {
      throw ApiException('登录已过期');
    } else {
      throw ApiException('打卡失败: ${response.statusCode}');
    }
  }
  
  /// 上报步数（用于自动打卡判断）
  Future<StepCheckInResult> reportSteps(int stepCount, {int? threshold}) async {
    final response = await _client.post(
      Uri.parse('$baseUrl/checkin/auto/steps'),
      headers: _headers,
      body: jsonEncode({
        'stepCount': stepCount,
        'threshold': threshold ?? 100,
      }),
    ).timeout(timeout);
    
    final data = _handleResponse(response);
    return StepCheckInResult.fromJson(data);
  }
  
  /// 上报活动（用于自动打卡）
  Future<CheckInResult> reportActivity({String? deviceInfo}) async {
    final response = await _client.post(
      Uri.parse('$baseUrl/checkin/auto/activity'),
      headers: _headers,
      body: jsonEncode({
        'deviceInfo': deviceInfo,
      }),
    ).timeout(timeout);
    
    final data = _handleResponse(response);
    return CheckInResult.fromJson(data);
  }
  
  /// 获取用户状态
  Future<UserStatus> getUserStatus() async {
    final response = await _client.get(
      Uri.parse('$baseUrl/checkin/status'),
      headers: _headers,
    ).timeout(timeout);
    
    final data = _handleResponse(response);
    return UserStatus.fromJson(data);
  }

  // ========== 设置与个人资料 API ==========

  /// 获取个人资料和配置
  Future<Map<String, dynamic>> getProfile() async {
    final response = await _client.get(
      Uri.parse('$baseUrl/settings/profile'),
      headers: _headers,
    ).timeout(timeout);
    return _handleResponse(response);
  }

  /// 更新邮箱
  Future<void> updateEmail(String email) async {
    final response = await _client.put(
      Uri.parse('$baseUrl/settings/email'),
      headers: _headers,
      body: jsonEncode({'email': email}),
    ).timeout(timeout);
    _handleResponse(response);
  }

  /// 修改密码
  Future<void> updatePassword(String oldPassword, String newPassword) async {
    final encryptedOld = await _encryptPassword(oldPassword);
    final encryptedNew = await _encryptPassword(newPassword);

    final response = await _client.put(
      Uri.parse('$baseUrl/settings/password'),
      headers: _headers,
      body: jsonEncode({
        'oldPassword': encryptedOld,
        'newPassword': encryptedNew,
      }),
    ).timeout(timeout);
    _handleResponse(response);
  }

  /// 更新通用设置
  Future<void> updateUserSettings(Map<String, dynamic> settings) async {
    final response = await _client.put(
      Uri.parse('$baseUrl/settings/auto-checkin'),
      headers: _headers,
      body: jsonEncode(settings),
    ).timeout(timeout);
    _handleResponse(response);
  }

  // ========== 紧急联系人 API ==========

  /// 获取联系人列表
  Future<List<dynamic>> getContacts() async {
    final response = await _client.get(
      Uri.parse('$baseUrl/contacts'),
      headers: _headers,
    ).timeout(timeout);
    return _handleResponse(response) as List<dynamic>;
  }

  /// 添加联系人
  Future<void> addContact(Map<String, dynamic> contact) async {
    // 加密敏感值
    final encryptedValue = await _encryptPassword(contact['contactValue']);
    final secureContact = Map<String, dynamic>.from(contact);
    secureContact['contactValue'] = encryptedValue;

    final response = await _client.post(
      Uri.parse('$baseUrl/contacts'),
      headers: _headers,
      body: jsonEncode(secureContact),
    ).timeout(timeout);
    _handleResponse(response);
  }

  /// 删除联系人
  Future<void> deleteContact(int id) async {
    final response = await _client.delete(
      Uri.parse('$baseUrl/contacts/$id'),
      headers: _headers,
    ).timeout(timeout);
    _handleResponse(response);
  }

  /// 启用/禁用联系人
  Future<void> toggleContact(int id) async {
    final response = await _client.put(
      Uri.parse('$baseUrl/contacts/$id/toggle'),
      headers: _headers,
    ).timeout(timeout);
    _handleResponse(response);
  }

  /// 统一处理响应 (支持 Result<T> 格式)
  dynamic _handleResponse(http.Response response) {
    late Map<String, dynamic> json;
    try {
      json = jsonDecode(response.body);
    } catch (e) {
      throw ApiException('服务器返回格式错误 (非JSON): ${response.body}');
    }

    // 后端现在统一返回 Result 格式: {code, success, message, data}
    if (json.containsKey('success')) {
      if (json['success'] == true) {
        return json['data'];
      } else {
        throw ApiException(json['message'] ?? '业务操作失败');
      }
    }

    // 兼容可能存在的直接返回
    if (response.statusCode >= 200 && response.statusCode < 300) {
      return json;
    } else {
      throw ApiException(json['message'] ?? '请求失败: ${response.statusCode}');
    }
  }
}

// ========== 数据模型 ==========

/// 打卡结果
class CheckInResult {
  final bool success;
  final String message;
  final DateTime nextDeadline;
  final int countdownSeconds;
  
  CheckInResult({
    required this.success,
    required this.message,
    required this.nextDeadline,
    required this.countdownSeconds,
  });
  
  factory CheckInResult.fromJson(Map<String, dynamic> json) {
    return CheckInResult(
      success: json['success'] ?? false,
      message: json['message'] ?? '',
      nextDeadline: DateTime.parse(json['data']['nextDeadline']),
      countdownSeconds: json['data']['countdownSeconds'] ?? 0,
    );
  }
}

/// 步数打卡结果
class StepCheckInResult {
  final bool success;
  final bool triggered; // 是否触发了自动打卡
  final int stepCount;
  final int threshold;
  final String message;
  final DateTime? nextDeadline;
  
  StepCheckInResult({
    required this.success,
    required this.triggered,
    required this.stepCount,
    required this.threshold,
    required this.message,
    this.nextDeadline,
  });
  
  factory StepCheckInResult.fromJson(Map<String, dynamic> json) {
    return StepCheckInResult(
      success: json['success'] ?? false,
      triggered: json['triggered'] ?? false,
      stepCount: json['stepCount'] ?? 0,
      threshold: json['threshold'] ?? 100,
      message: json['message'] ?? '',
      nextDeadline: json['nextDeadline'] != null 
          ? DateTime.parse(json['nextDeadline']) 
          : null,
    );
  }
}

/// 用户状态
class UserStatus {
  final int userId;
  final bool isAlive;
  final DateTime lastCheckinAt;
  final DateTime nextDeadline;
  final int consecutiveDays;
  final int totalCheckins;
  final int countdownSeconds;
  final int todaySteps;
  
  UserStatus({
    required this.userId,
    required this.isAlive,
    required this.lastCheckinAt,
    required this.nextDeadline,
    required this.consecutiveDays,
    required this.totalCheckins,
    required this.countdownSeconds,
    required this.todaySteps,
  });
  
  factory UserStatus.fromJson(Map<String, dynamic> json) {
    return UserStatus(
      userId: json['userId'] ?? 0,
      isAlive: json['isAlive'] ?? false,
      lastCheckinAt: DateTime.parse(json['lastCheckinAt']),
      nextDeadline: DateTime.parse(json['nextDeadline']),
      consecutiveDays: json['consecutiveDays'] ?? 0,
      totalCheckins: json['totalCheckins'] ?? 0,
      countdownSeconds: json['countdownSeconds'] ?? 0,
      todaySteps: json['todaySteps'] ?? 0,
    );
  }
}

/// 认证结果
class AuthResult {
  final String token;
  final int userId;
  final String username;
  
  AuthResult({required this.token, required this.userId, required this.username});
  
  factory AuthResult.fromJson(Map<String, dynamic> json) {
    return AuthResult(
      token: json['token'] ?? '',
      userId: json['userId'] ?? 0,
      username: json['username'] ?? '',
    );
  }
}

/// 应用全局配置
class AppConfig {
  final int defaultCountdownHours;
  final Map<String, String> uiTexts;
  final Map<String, bool> features;
  
  AppConfig({
    required this.defaultCountdownHours,
    required this.uiTexts,
    required this.features,
  });
  
  factory AppConfig.fromJson(Map<String, dynamic> json) {
    return AppConfig(
      defaultCountdownHours: json['defaultCountdownHours'] ?? 24,
      uiTexts: Map<String, String>.from(json['uiTexts'] ?? {}),
      features: Map<String, bool>.from(json['features'] ?? {}),
    );
  }
  
  factory AppConfig.defaults() {
    return AppConfig(
      defaultCountdownHours: 24,
      uiTexts: {
        'appTitle': 'Still Here',
        'mainButtonAlive': 'LIVE',
      },
      features: {},
    );
  }
}

/// API 异常
class ApiException implements Exception {
  final String message;
  
  ApiException(this.message);
  
  @override
  String toString() => 'ApiException: $message';
}

