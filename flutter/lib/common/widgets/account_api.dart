import 'dart:async';
import 'dart:convert';

import 'package:flutter_hbb/consts.dart';
import 'package:flutter_hbb/models/platform_model.dart';
import 'package:flutter_hbb/utils/http_service.dart' as http;

class AccountApiResult {
  final String code;
  final String msg;
  AccountApiResult(this.code, this.msg);

  bool get isOk => code == 'OK';

  factory AccountApiResult.fromJson(Map<String, dynamic> json) {
    return AccountApiResult(
      (json['code'] ?? '').toString(),
      (json['msg'] ?? '').toString(),
    );
  }
}

class DeviceLedgerInfo {
  final int leaseExpire;
  final int hostExpire;
  final String ip;
  final bool leaseExpired;
  DeviceLedgerInfo(
      this.leaseExpire, this.hostExpire, this.ip, this.leaseExpired);

  factory DeviceLedgerInfo.fromJson(Map<String, dynamic> json) {
    return DeviceLedgerInfo(
      (json['lease_expire'] ?? 0) as int,
      (json['host_expire'] ?? 0) as int,
      (json['ip'] ?? '').toString(),
      json['lease_expired'] == true,
    );
  }
}

class AccountApi {
  static const _timeout = Duration(seconds: 10);

  static Future<String> _base() async {
    String host = '';
    try {
      host = await bind.mainGetOption(key: 'external-primary-server');
    } catch (_) {}
    if (host.isEmpty) {
      throw Exception('账号服务地址未配置');
    }
    return 'http://$host:$kAccountApiPort';
  }

  static Map<String, String> _headers() => {
        'Content-Type': 'application/json',
      };

  static Future<AccountApiResult> changePassword(
      String username, String oldPassword, String newPassword) async {
    final base = await _base();
    final resp = await http
        .post(
          Uri.parse('$base/change-password'),
          headers: _headers(),
          body: jsonEncode({
            'username': username,
            'old_password': oldPassword,
            'new_password': newPassword,
          }),
        )
        .timeout(_timeout);
    return _parse(resp);
  }

  static Future<DeviceLedgerInfo?> deviceInfo(String deviceId) async {
    try {
      final base = await _base();
      final resp = await http
          .get(
            Uri.parse(
                '$base/api/device/info?device_id=${Uri.encodeQueryComponent(deviceId)}'),
            headers: _headers(),
          )
          .timeout(_timeout);
      if (resp.statusCode != 200) return null;
      final data = jsonDecode(resp.body);
      if (data is Map<String, dynamic> && data['code'] == 'OK') {
        return DeviceLedgerInfo.fromJson(data);
      }
    } catch (_) {}
    return null;
  }

  static Future<AccountApiResult> activate(
      String code, String kind, String deviceId, String account) async {
    try {
      final base = await _base();
      final resp = await http
          .post(
            Uri.parse('$base/api/activate'),
            headers: _headers(),
            body: jsonEncode({
              'code': code,
              'kind': kind,
              'device_id': deviceId,
              'account': account,
            }),
          )
          .timeout(_timeout);
      return _parse(resp);
    } catch (_) {
      return AccountApiResult('NETWORK_ERROR', '网络异常');
    }
  }

  static Future<AccountApiResult> register(String username, String password,
      String a1, String a2, String a3, String inviteCode) async {
    try {
      final base = await _base();
      final resp = await http
          .post(
            Uri.parse('$base/register'),
            headers: _headers(),
            body: jsonEncode({
              'username': username,
              'password': password,
              'answer1': a1,
              'answer2': a2,
              'answer3': a3,
              'rustdesk_id': await bind.mainGetMyId(),
              'invite_code': inviteCode,
            }),
          )
          .timeout(_timeout);
      return _parse(resp);
    } catch (_) {
      return AccountApiResult('NETWORK_ERROR', '网络异常');
    }
  }

  static Future<AccountApiResult> recoverPassword(String username, String a1,
      String a2, String a3, String newPassword) async {
    try {
      final base = await _base();
      final resp = await http
          .post(
            Uri.parse('$base/recover-password'),
            headers: _headers(),
            body: jsonEncode({
              'username': username,
              'answer1': a1,
              'answer2': a2,
              'answer3': a3,
              'new_password': newPassword,
            }),
          )
          .timeout(_timeout);
      return _parse(resp);
    } catch (_) {
      return AccountApiResult('NETWORK_ERROR', '网络异常');
    }
  }

  static Future<AccountApiResult> addDevice(
      String username, String deviceCode) async {
    try {
      final base = await _base();
      final resp = await http
          .post(
            Uri.parse('$base/add-device'),
            headers: _headers(),
            body: jsonEncode({
              'username': username,
              'device_code': deviceCode,
            }),
          )
          .timeout(_timeout);
      return _parse(resp);
    } catch (_) {
      return AccountApiResult('NETWORK_ERROR', '网络异常');
    }
  }

  static Future<int> pendingCount() async {
    try {
      final base = await _base();
      final resp = await http
          .get(
            Uri.parse('$base/pending-count'),
            headers: _headers(),
          )
          .timeout(_timeout);
      if (resp.statusCode != 200) return 0;
      final data = jsonDecode(resp.body);
      if (data is Map<String, dynamic> && data['code'] == 'OK') {
        final d = data['data'];
        if (d is Map<String, dynamic>) {
          return (d['count'] ?? 0) as int;
        }
      }
    } catch (_) {}
    return 0;
  }

    // 探测新地址是否为可用 API，成功返回 true
  static Future<bool> probeServerConfig(String ip) async {
    try {
      final resp = await http
          .get(
            Uri.parse('http://$ip:$kAccountApiPort/api/server-config'),
            headers: _headers(),
          )
          .timeout(_timeout);
      if (resp.statusCode != 200) return false;
      final data = jsonDecode(resp.body);
      return data is Map<String, dynamic> && data.containsKey('server_key');
    } catch (_) {
      return false;
    }
  }

  static AccountApiResult _parse(http.Response resp) {
    try {
      final data = jsonDecode(resp.body);
      if (data is Map<String, dynamic>) {
        return AccountApiResult.fromJson(data);
      }
    } catch (_) {}
    return AccountApiResult('SERVER_ERROR', '服务器异常');
  }
}