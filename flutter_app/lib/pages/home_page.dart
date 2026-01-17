import 'package:flutter/material.dart';
import 'dart:async';
import '../services/api_service.dart';
import '../widgets/alive_button.dart';
import '../widgets/responsive_container.dart';
import 'login_page.dart';  // 简化导入别名
import 'settings_page.dart';

/// 主页面 - 打卡核心界面
class HomePage extends StatefulWidget {
  const HomePage({super.key});

  @override
  State<HomePage> createState() => _HomePageState();
}

class _HomePageState extends State<HomePage> {
  /// 是否正在加载
  bool _isLoading = false;
  
  /// 倒计时剩余秒数
  int _countdownSeconds = 24 * 60 * 60; // 默认24小时
  
  /// 连续打卡天数
  int _consecutiveDays = 7;
  
  /// 累计打卡次数
  int _totalCheckins = 128;
  
  /// 倒计时定时器
  Timer? _countdownTimer;
  
  /// 用户状态
  bool _isAlive = true;
  
  /// 全局配置
  AppConfig? _appConfig;

  @override
  void initState() {
    super.initState();
    _loadConfig();
  }
  
  @override
  void dispose() {
    _countdownTimer?.cancel();
    super.dispose();
  }
  
  /// 加载后端配置及用户状态
  Future<void> _loadConfig() async {
    try {
      // 1. 获取全局配置
      final config = await ApiService().getAppConfig();
      
      // 2. 获取用户实时状态 (剩余时间、连胜天数等)
      UserStatus? status;
      try {
        status = await ApiService().getUserStatus();
      } catch (e) {
        debugPrint('获取用户状态失败: $e');
      }

      if (mounted) {
        setState(() {
          _appConfig = config;
          
          if (status != null) {
            _countdownSeconds = status.countdownSeconds;
            _isAlive = status.isAlive;
            _consecutiveDays = status.consecutiveDays;
            _totalCheckins = status.totalCheckins;
          } else {
            // 获取状态失败时的降级处理：使用默认配置重置
            _countdownSeconds = config.defaultCountdownHours * 3600;
          }
        });
        _startCountdown();
      }
    } catch (e) {
      debugPrint('加载数据失败: $e');
    }
  }
  
  /// 启动倒计时
  void _startCountdown() {
    _countdownTimer?.cancel();
    _countdownTimer = Timer.periodic(const Duration(seconds: 1), (timer) {
      if (mounted) {
        setState(() {
          if (_countdownSeconds > 0) {
            _countdownSeconds--;
          } else {
            // 倒计时结束，用户"死亡"
            _isAlive = false;
            timer.cancel();
          }
        });
      }
    });
  }
  
  /// 处理打卡
  Future<void> _handleCheckIn() async {
    if (_isLoading) return;
    
    setState(() => _isLoading = true);
    
    try {
      final result = await ApiService().checkIn();
      
      if (!mounted) return;
      
      setState(() {
        _isLoading = false;
        _isAlive = true;
        _countdownSeconds = result.countdownSeconds;
        _totalCheckins++;
        _startCountdown();
      });
    } catch (e) {
      if (!mounted) return;
      
      setState(() => _isLoading = false);
      
      if (e.toString().contains('登录已过期') || e.toString().contains('请先登录')) {
          // 跳转回登录页
          Navigator.of(context).pushReplacement(
            MaterialPageRoute(builder: (context) => const LoginPage()),
          );
      }
      
      ScaffoldMessenger.of(context).showSnackBar(
        SnackBar(
          content: Row(
            children: [
              const Icon(Icons.error_outline, color: Colors.white),
              const SizedBox(width: 8),
              Expanded(child: Text('打卡失败: ${e.toString().replaceAll('ApiException: ', '')}')),
            ],
          ),
          backgroundColor: Theme.of(context).colorScheme.error,
          behavior: SnackBarBehavior.floating,
        ),
      );
    }
  }
  
  /// 获取动态文本
  String _getText(String key, [String defaultValue = '']) {
    return _appConfig?.uiTexts[key] ?? defaultValue;
  }

  @override
  Widget build(BuildContext context) {
    // 等待配置加载完成再显示主内容
    if (_appConfig == null) {
        return const Scaffold(
            body: Center(child: CircularProgressIndicator(color: Color(0xFF00F5FF))),
        );
    }
    
    return Scaffold(
      body: ResponsiveContainer(
        child: Container(
          // 深色渐变背景
          decoration: const BoxDecoration(
            gradient: LinearGradient(
              begin: Alignment.topCenter,
              end: Alignment.bottomCenter,
              colors: [
                Color(0xFF0A0A0A),
                Color(0xFF0D0D1A),
                Color(0xFF0A0A0A),
              ],
            ),
          ),
          child: Column(
            children: [
              // 顶部状态栏
              _buildStatusBar(),
              
              // 中间主体区域
              Expanded(
                child: Center(
                  child: Column(
                    mainAxisAlignment: MainAxisAlignment.center,
                    children: [
                      const Text(
                        '安全确认机制',
                        style: TextStyle(
                          color: Colors.white,
                          fontSize: 28,
                          fontWeight: FontWeight.w300,
                        ),
                      ),
                      const SizedBox(height: 16),
                      Container(
                        padding: const EdgeInsets.symmetric(horizontal: 24),
                        constraints: const BoxConstraints(maxWidth: 360),
                        child: const Text(
                          '点击下方按钮以确认您目前安全。如果倒计时归零，系统将自动启动紧急预案并通知您的联系人。',
                          textAlign: TextAlign.center,
                          style: TextStyle(
                            color: Colors.white54,
                            fontSize: 12,
                            height: 1.4,
                          ),
                        ),
                      ),
                      const SizedBox(height: 48),
                      AliveButton(
                        size: ResponsiveBreakpoints.getButtonSize(context),
                        onPressed: _handleCheckIn,
                        isLoading: _isLoading,
                        countdownSeconds: _countdownSeconds,
                        buttonText: _isAlive ? _getText('mainButtonAlive', '活着') : _getText('mainButtonDead', '离线'),
                      ),
                    ],
                  ),
                ),
              ),
              
              // 底部统计区域
              _buildStatsSection(),
            ],
          ),
        ),
      ),
    );
  }
  
  /// 构建顶部状态栏
  Widget _buildStatusBar() {
    return Container(
      padding: const EdgeInsets.symmetric(horizontal: 20, vertical: 16),
      child: Row(
        mainAxisAlignment: MainAxisAlignment.spaceBetween,
        children: [
          // 占位，保持设置按钮靠右
          const SizedBox(width: 40),
          
          /* 顶部状态指示 (已移至底部)
          Row(
            children: [
              // 状态指示灯
              Container(
                width: 12,
                height: 12,
                decoration: BoxDecoration(
                  shape: BoxShape.circle,
                  color: _isAlive 
                      ? const Color(0xFF00FF88) 
                      : const Color(0xFFFF4757),
                  boxShadow: [
                    BoxShadow(
                      color: (_isAlive 
                          ? const Color(0xFF00FF88) 
                          : const Color(0xFFFF4757))
                          .withOpacity(0.5),
                      blurRadius: 8,
                      spreadRadius: 2,
                    ),
                  ],
                ),
              ),
              const SizedBox(width: 8),
              Text(
                _isAlive ? _getText('statusAlive', '状态正常') : _getText('statusDanger', '危险'),
                style: TextStyle(
                  color: _isAlive 
                      ? const Color(0xFF00FF88) 
                      : const Color(0xFFFF4757),
                  fontSize: 14,
                  fontWeight: FontWeight.w500,
                ),
              ),
            ],
          ),
          */
          
          // 设置按钮
          IconButton(
            icon: const Icon(Icons.settings_outlined),
            color: Colors.white54,
            onPressed: () {
               // 跳转设置页
               Navigator.of(context).push(
                 MaterialPageRoute(builder: (context) => const SettingsPage()),
               );
            },
          ),
        ],
      ),
    );
  }
  
  /// 构建底部统计区域
  Widget _buildStatsSection() {
    // 新布局：状态 + 检测间隔
    return Container(
      padding: const EdgeInsets.symmetric(horizontal: 60, vertical: 40),
      child: Row(
        mainAxisAlignment: MainAxisAlignment.spaceBetween,
        children: [
          // 左侧：当前状态
          Column(
            children: [
              const Text(
                '当前状态',
                style: TextStyle(
                  color: Colors.white38, 
                  fontSize: 14,
                  letterSpacing: 1,
                ),
              ),
              const SizedBox(height: 12),
              Text(
                _isAlive ? '状态正常' : '异常',
                style: TextStyle(
                  color: _isAlive ? const Color(0xFF10B981) : const Color(0xFFEF4444),
                  fontSize: 24,
                  fontWeight: FontWeight.bold,
                  letterSpacing: 1,
                ),
              ),
            ],
          ),
          
          // 右侧：检测间隔
          Column(
            children: [
              const Text(
                '检测间隔',
                style: TextStyle(
                  color: Colors.white38, 
                  fontSize: 14,
                  letterSpacing: 1,
                ),
              ),
              const SizedBox(height: 12),
              Text(
                '${_appConfig?.defaultCountdownHours ?? 24} 小时',
                style: const TextStyle(
                  color: Colors.white, // Colors.white70
                  fontSize: 24,
                  fontWeight: FontWeight.bold,
                  letterSpacing: 1,
                ),
              ),
            ],
          ),
        ],
      ),
    );

    /* 原有统计数据 (已注释)
    return Container(
      padding: const EdgeInsets.symmetric(horizontal: 20, vertical: 24),
      child: Row(
        mainAxisAlignment: MainAxisAlignment.spaceAround,
        children: [
          _buildStatItem(
            icon: Icons.local_fire_department,
            value: '$_consecutiveDays',
            label: _getText('statsStreak', '连续天数'),
            color: const Color(0xFFFF9500),
          ),
          _buildDivider(),
          _buildStatItem(
            icon: Icons.favorite,
            value: '$_totalCheckins',
            label: _getText('statsTotal', '累计打卡'),
            color: const Color(0xFFFF0080),
          ),
          _buildDivider(),
          _buildStatItem(
            icon: Icons.directions_walk,
            value: '1,234', // 暂时硬编码数据，待后端接口
            label: _getText('statsSteps', '今日步数'),
            color: const Color(0xFF00F5FF),
          ),
        ],
      ),
    );
    */
  }
  
  /// 构建单个统计项
  Widget _buildStatItem({
    required IconData icon,
    required String value,
    required String label,
    required Color color,
  }) {
    return Column(
      mainAxisSize: MainAxisSize.min,
      children: [
        Icon(icon, color: color, size: 24),
        const SizedBox(height: 4),
        Text(
          value,
          style: TextStyle(
            color: Colors.white,
            fontSize: 20,
            fontWeight: FontWeight.bold,
          ),
        ),
        const SizedBox(height: 2),
        Text(
          label,
          style: const TextStyle(
            color: Colors.white54,
            fontSize: 12,
          ),
        ),
      ],
    );
  }
  
  /// 构建分隔线
  Widget _buildDivider() {
    return Container(
      width: 1,
      height: 40,
      color: Colors.white12,
    );
  }
}
