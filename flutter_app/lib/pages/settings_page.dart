import 'package:flutter/material.dart';
import '../widgets/responsive_container.dart';
import 'package:shared_preferences/shared_preferences.dart';
import '../services/api_service.dart';
import 'login_page.dart';

class SettingsPage extends StatefulWidget {
  const SettingsPage({super.key});

  @override
  State<SettingsPage> createState() => _SettingsPageState();
}

class _SettingsPageState extends State<SettingsPage> {
  final ApiService _apiService = ApiService();
  
  String _nickname = "加载中...";
  String _phone = "****";
  String _rawPhone = "";
  String _email = "";
  String _rawEmail = "";
  bool _enableAutoCheckIn = false;
  Map<String, dynamic> _settings = {};
  List<dynamic> _contacts = [];
  bool _isLoading = true;

  @override
  void initState() {
    super.initState();
    _loadData();
  }

  Future<void> _loadData() async {
    setState(() => _isLoading = true);
    try {
      final profile = await _apiService.getProfile();
      await _loadContacts(silent: true);
      
      setState(() {
        _nickname = profile['nickname'];
        _phone = profile['maskedPhone'] ?? profile['phone'];
        _rawPhone = profile['phone'] ?? "";
        _email = profile['maskedEmail'] ?? profile['email'] ?? "";
        _rawEmail = profile['email'] ?? "";
        _settings = profile['settings'] ?? {};
        _enableAutoCheckIn = _settings['autoCheckinEnabled'] ?? false;
        _isLoading = false;
      });
    } catch (e) {
      if (mounted) {
        ScaffoldMessenger.of(context).showSnackBar(
          SnackBar(content: Text('获取数据失败: $e')),
        );
      }
      setState(() => _isLoading = false);
    }
  }

  Future<void> _loadContacts({bool silent = false}) async {
    try {
      final contacts = await _apiService.getContacts();
      setState(() {
        _contacts = contacts;
      });
    } catch (e) {
      if (!silent) {
        ScaffoldMessenger.of(context).showSnackBar(
          SnackBar(content: Text('获取联系人失败: $e')),
        );
      }
    }
  }

  Future<void> _updateAutoCheckin(bool value) async {
    try {
      final newSettings = Map<String, dynamic>.from(_settings);
      newSettings['autoCheckinEnabled'] = value;
      await _apiService.updateUserSettings(newSettings);
      setState(() {
        _enableAutoCheckIn = value;
        _settings = newSettings;
      });
    } catch (e) {
      ScaffoldMessenger.of(context).showSnackBar(
        SnackBar(content: Text('更新设置失败: $e')),
      );
    }
  }

  @override
  Widget build(BuildContext context) {
    if (_isLoading) {
      return Scaffold(
        backgroundColor: const Color(0xFF0A0A0A),
        body: const Center(child: CircularProgressIndicator(color: Color(0xFF00F5FF))),
      );
    }

    return Scaffold(
      appBar: AppBar(
        title: const Text('设置'),
        backgroundColor: Colors.transparent,
      ),
      body: ResponsiveContainer(
        child: Container(
          color: const Color(0xFF0A0A0A),
          child: ListView(
            padding: const EdgeInsets.all(16),
            children: [
              _buildSectionHeader('账号安全'),
              _buildListTile(
                icon: Icons.person_outline,
                title: '昵称',
                subtitle: _nickname,
              ),
              _buildListTile(
                icon: Icons.phone_android_outlined,
                title: '绑定手机',
                subtitle: _phone,
              ),
              _buildListTile(
                icon: Icons.email_outlined,
                title: '绑定邮箱',
                subtitle: _email.isEmpty ? '未设置' : _email,
                onTap: _showEmailDialog,
              ),
              _buildListTile(
                icon: Icons.lock_outline,
                title: '修改密码',
                onTap: _showPasswordDialog,
              ),
              
              const SizedBox(height: 24),
              _buildSectionHeader('自动打卡 (Auto-Life)'),
              SwitchListTile(
                value: _enableAutoCheckIn,
                onChanged: (val) => _updateAutoCheckin(val),
                title: const Text('启用步数自动打卡', style: TextStyle(color: Colors.white)),
                subtitle: const Text('检测到运动活动时尝试自动续命', style: TextStyle(color: Colors.white54)),
                secondary: const Icon(Icons.directions_walk, color: Color(0xFF00F5FF)),
                activeColor: const Color(0xFF00F5FF),
                contentPadding: EdgeInsets.zero,
              ),
              
              const SizedBox(height: 24),
              _buildSectionHeader('紧急联系人'),
              _buildListTile(
                icon: Icons.person_add_outlined,
                title: '添加联系人',
                subtitle: '在您失联时通知他们',
                onTap: _showAddContactDialog,
                trailing: const Icon(Icons.add, color: Color(0xFF00F5FF)),
              ),
              
              // 联系人列表
              ..._contacts.map((c) => _buildContactItem(c)),

              const SizedBox(height: 48),
              OutlinedButton(
                onPressed: () async {
                  final confirmed = await showDialog<bool>(
                    context: context,
                    builder: (context) => AlertDialog(
                      backgroundColor: const Color(0xFF1A1A1A),
                      title: const Text('确认退出', style: TextStyle(color: Colors.white)),
                      content: const Text('确定要退出登录吗？', style: TextStyle(color: Colors.white70)),
                      actions: [
                        TextButton(onPressed: () => Navigator.pop(context, false), child: const Text('取消')),
                        TextButton(
                          onPressed: () => Navigator.pop(context, true),
                          child: const Text('退出', style: TextStyle(color: Colors.redAccent)),
                        ),
                      ],
                    ),
                  );

                  if (confirmed != true) return;

                  await _apiService.logout();
                  if (context.mounted) {
                    Navigator.of(context).pushAndRemoveUntil(
                      MaterialPageRoute(builder: (context) => const LoginPage()),
                      (route) => false,
                    );
                  }
                },
                style: OutlinedButton.styleFrom(
                  foregroundColor: Colors.redAccent,
                  side: const BorderSide(color: Colors.redAccent),
                  padding: const EdgeInsets.symmetric(vertical: 16),
                ),
                child: const Text('退出登录'),
              ),
            ],
          ),
        ),
      ),
    );
  }

  Widget _buildContactItem(dynamic contact) {
    return Container(
      margin: const EdgeInsets.only(top: 8),
      decoration: BoxDecoration(
        color: Colors.white.withOpacity(0.05),
        borderRadius: BorderRadius.circular(12),
      ),
      child: ListTile(
        leading: CircleAvatar(
          backgroundColor: const Color(0xFF00F5FF).withOpacity(0.2),
          child: Text(contact['name'][0], style: const TextStyle(color: Color(0xFF00F5FF))),
        ),
        title: Text(contact['name'], style: const TextStyle(color: Colors.white)),
        subtitle: Text('${contact['relation']} · ${contact['maskedValue'] ?? contact['contactValue']}', 
            style: const TextStyle(color: Colors.white54)),
        trailing: Wrap(
          children: [
            Switch(
              value: contact['isEnabled'] ?? true,
              onChanged: (_) => _toggleContact(contact['id']),
              activeColor: const Color(0xFF00F5FF),
            ),
            IconButton(
              icon: const Icon(Icons.delete_outline, color: Colors.redAccent),
              onPressed: () => _deleteContact(contact['id'], contact['name']),
            ),
          ],
        ),
      ),
    );
  }

  // --- 交互对话框 ---

  void _showEmailDialog() {
    final controller = TextEditingController(text: _rawEmail);
    showDialog(
      context: context,
      builder: (context) => AlertDialog(
        backgroundColor: const Color(0xFF1A1A1A),
        title: const Text('修改邮箱', style: TextStyle(color: Colors.white)),
        content: TextField(
          controller: controller,
          style: const TextStyle(color: Colors.white),
          decoration: const InputDecoration(
            hintText: '输入新邮箱',
            hintStyle: TextStyle(color: Colors.white24),
          ),
        ),
        actions: [
          TextButton(onPressed: () => Navigator.pop(context), child: const Text('取消')),
          TextButton(
            onPressed: () async {
              try {
                final newEmail = controller.text;
                await _apiService.updateEmail(newEmail);
                Navigator.pop(context);
                
                // 局部更新并应用简单脱敏逻辑展示
                setState(() {
                  _rawEmail = newEmail;
                  if (newEmail.contains('@')) {
                    final parts = newEmail.split('@');
                    if (parts[0].length > 2) {
                      _email = "${parts[0][0]}***${parts[0][parts[0].length-1]}@${parts[1]}";
                    } else {
                      _email = "${parts[0][0]}***@${parts[1]}";
                    }
                  } else {
                    _email = newEmail;
                  }
                });
                
                ScaffoldMessenger.of(context).showSnackBar(const SnackBar(content: Text('邮箱更新成功')));
              } catch ( e) {
                ScaffoldMessenger.of(context).showSnackBar(SnackBar(content: Text('更新失败: $e')));
              }
            },
            child: const Text('确定', style: TextStyle(color: Color(0xFF00F5FF))),
          ),
        ],
      ),
    );
  }

  void _showPasswordDialog() {
    final oldCtrl = TextEditingController();
    final newCtrl = TextEditingController();
    showDialog(
      context: context,
      builder: (context) => AlertDialog(
        backgroundColor: const Color(0xFF1A1A1A),
        title: const Text('修改密码', style: TextStyle(color: Colors.white)),
        content: Column(
          mainAxisSize: MainAxisSize.min,
          children: [
            TextField(
              controller: oldCtrl,
              obscureText: true,
              style: const TextStyle(color: Colors.white),
              decoration: const InputDecoration(labelText: '旧密码', labelStyle: TextStyle(color: Colors.white54)),
            ),
            TextField(
              controller: newCtrl,
              obscureText: true,
              style: const TextStyle(color: Colors.white),
              decoration: const InputDecoration(labelText: '新密码', labelStyle: TextStyle(color: Colors.white54)),
            ),
          ],
        ),
        actions: [
          TextButton(onPressed: () => Navigator.pop(context), child: const Text('取消')),
          TextButton(
            onPressed: () async {
              try {
                await _apiService.updatePassword(oldCtrl.text, newCtrl.text);
                Navigator.pop(context);
                ScaffoldMessenger.of(context).showSnackBar(const SnackBar(content: Text('修改密码成功')));
              } catch (e) {
                ScaffoldMessenger.of(context).showSnackBar(SnackBar(content: Text('失败: $e')));
              }
            },
            child: const Text('修改', style: TextStyle(color: Color(0xFF00F5FF))),
          ),
        ],
      ),
    );
  }

  void _showAddContactDialog() {
    final nameCtrl = TextEditingController();
    final valueCtrl = TextEditingController();
    String relation = '朋友';
    
    // 切换回仅支持 Email，手机号逻辑暂时注释
    const String type = 'EMAIL'; 
    // const String type = 'SMS'; 

    showDialog(
      context: context,
      builder: (context) => StatefulBuilder(
        builder: (context, setDialogState) => AlertDialog(
          backgroundColor: const Color(0xFF1A1A1A),
          title: const Text('添加紧急联系人', style: TextStyle(color: Colors.white)),
          content: SingleChildScrollView(
            child: Column(
              mainAxisSize: MainAxisSize.min,
              children: [
                TextField(
                  controller: nameCtrl, 
                  style: const TextStyle(color: Colors.white), 
                  decoration: const InputDecoration(labelText: '姓名', labelStyle: TextStyle(color: Colors.white54))
                ),
                const SizedBox(height: 16),
                DropdownButtonFormField<String>(
                  value: relation,
                  dropdownColor: const Color(0xFF1A1A1A),
                  style: const TextStyle(color: Colors.white),
                  decoration: const InputDecoration(labelText: '关系', labelStyle: TextStyle(color: Colors.white54)),
                  items: ['朋友', '家人', '配偶', '其他'].map((e) => DropdownMenuItem(value: e, child: Text(e))).toList(),
                  onChanged: (v) => setDialogState(() => relation = v!),
                ),
                const SizedBox(height: 16),
                TextField(
                  controller: valueCtrl, 
                  keyboardType: TextInputType.emailAddress,
                  style: const TextStyle(color: Colors.white), 
                  decoration: const InputDecoration(
                    labelText: '邮箱地址', 
                    labelStyle: TextStyle(color: Colors.white54),
                    helperText: '将通过邮件发送预警通知',
                    helperStyle: TextStyle(color: Colors.white24),
                  )
                ),
                /* 手机号输入框备份
                TextField(
                  controller: valueCtrl, 
                  keyboardType: TextInputType.phone,
                  style: const TextStyle(color: Colors.white), 
                  decoration: const InputDecoration(
                    labelText: '手机号', 
                    labelStyle: TextStyle(color: Colors.white54),
                    helperText: '仅支持中国大陆手机号',
                    helperStyle: TextStyle(color: Colors.white24),
                  )
                ),
                */
              ],
            ),
          ),
          actions: [
            TextButton(onPressed: () => Navigator.pop(context), child: const Text('取消')),
            TextButton(
              onPressed: () async {
                final value = valueCtrl.text.trim();
                final name = nameCtrl.text.trim();
                
                if (name.isEmpty) {
                  ScaffoldMessenger.of(context).showSnackBar(const SnackBar(content: Text('请输入姓名')));
                  return;
                }
                
                // Email 验证
                if (!RegExp(r'^[\w-\.]+@([\w-]+\.)+[\w-]{2,4}$').hasMatch(value)) {
                  ScaffoldMessenger.of(context).showSnackBar(const SnackBar(content: Text('请输入有效的邮箱地址')));
                  return;
                }

                /* 手机号验证备份
                if (!RegExp(r'^1[3-9]\d{9}$').hasMatch(value)) {
                  ScaffoldMessenger.of(context).showSnackBar(const SnackBar(content: Text('请输入有效的11位手机号')));
                  return;
                }
                */

                try {
                  await _apiService.addContact({
                    'name': name,
                    'relation': relation,
                    'contactType': type,
                    'contactValue': value,
                  });
                  if (context.mounted) {
                    Navigator.pop(context);
                    _loadContacts();
                  }
                } catch (e) {
                  ScaffoldMessenger.of(context).showSnackBar(SnackBar(content: Text('添加失败: $e')));
                }
              },
              child: const Text('添加', style: TextStyle(color: Color(0xFF00F5FF))),
            ),
          ],
        ),
      ),
    );
  }

  Future<void> _deleteContact(int id, String name) async {
    final confirmed = await showDialog<bool>(
      context: context,
      builder: (context) => AlertDialog(
        backgroundColor: const Color(0xFF1A1A1A),
        title: const Text('确认删除', style: TextStyle(color: Colors.white)),
        content: Text('确定要删除联系人 "$name" 吗？此操作无法撤销。', style: const TextStyle(color: Colors.white70)),
        actions: [
          TextButton(onPressed: () => Navigator.pop(context, false), child: const Text('取消')),
          TextButton(
            onPressed: () => Navigator.pop(context, true),
            child: const Text('删除', style: TextStyle(color: Colors.redAccent)),
          ),
        ],
      ),
    );

    if (confirmed != true) return;

    try {
      await _apiService.deleteContact(id);
      _loadContacts();
    } catch (e) {
      ScaffoldMessenger.of(context).showSnackBar(SnackBar(content: Text('删除失败: $e')));
    }
  }

  Future<void> _toggleContact(int id) async {
    final index = _contacts.indexWhere((c) => c['id'] == id);
    if (index == -1) return;

    final oldStatus = _contacts[index]['isEnabled'] ?? true;
    
    setState(() {
      _contacts[index]['isEnabled'] = !oldStatus;
    });

    try {
      await _apiService.toggleContact(id);
      // 成功，无需额外操作
    } catch (e) {
      // 失败，回滚状态
      setState(() {
        _contacts[index]['isEnabled'] = oldStatus;
      });
      ScaffoldMessenger.of(context).showSnackBar(SnackBar(content: Text('操作失败: $e')));
    }
  }

  // --- UI 构建组件 ---

  Widget _buildSectionHeader(String title) {
    return Padding(
      padding: const EdgeInsets.only(bottom: 12),
      child: Text(
        title,
        style: const TextStyle(
          color: Color(0xFF00F5FF),
          fontSize: 14,
          fontWeight: FontWeight.bold,
          letterSpacing: 1,
        ),
      ),
    );
  }

  Widget _buildListTile({
    required IconData icon,
    required String title,
    String? subtitle,
    VoidCallback? onTap,
    Widget? trailing,
  }) {
    return ListTile(
      contentPadding: EdgeInsets.zero,
      leading: Icon(icon, color: Colors.white70),
      title: Text(title, style: const TextStyle(color: Colors.white)),
      subtitle: subtitle != null 
          ? Text(subtitle, style: const TextStyle(color: Colors.white54)) 
          : null,
      trailing: trailing ?? (onTap != null ? const Icon(Icons.chevron_right, color: Colors.white24) : null),
      onTap: onTap,
    );
  }
}
