import 'package:flutter/material.dart';
import 'package:flutter/services.dart';
import 'dart:math' as math;

/// 核心打卡按钮组件
/// 
/// 【视觉设计】
/// 赛博朋克风格的巨大按钮，具有以下特点：
/// 1. 霓虹发光边缘
/// 2. 渐变填充
/// 3. 动态光晕效果
/// 
/// 【动画效果】（保持60fps流畅）
/// 1. 待机状态：平滑的"呼吸"效果（缩放+透明度+光晕脉动）
/// 2. 点击反馈：物理回弹效果 + 水波纹扩散
/// 3. 触感反馈：HapticFeedback.heavyImpact()
/// 
/// 【鸿蒙适配说明】
/// 1. 动画使用标准 Flutter AnimationController，鸿蒙完全支持
/// 2. HapticFeedback 在鸿蒙设备上可能表现不同，建议测试真机
/// 3. 渲染使用 Skia，鸿蒙 Flutter 同样基于 Skia，无需特殊适配
class AliveButton extends StatefulWidget {
  /// 点击回调
  final VoidCallback? onPressed;
  
  /// 按钮尺寸（直径）
  final double size;
  
  /// 是否处于加载中
  final bool isLoading;
  
  /// 倒计时剩余秒数（用于显示）
  final int? countdownSeconds;
  
  /// 按钮显示文本
  final String buttonText;
  
  const AliveButton({
    super.key,
    this.onPressed,
    this.size = 200,
    this.isLoading = false,
    this.countdownSeconds,
    this.buttonText = '活着',
  });

  @override
  State<AliveButton> createState() => _AliveButtonState();
}

class _AliveButtonState extends State<AliveButton> 
    with TickerProviderStateMixin {
  
  // ========== 动画控制器 ==========
  
  /// 呼吸动画控制器（待机状态的缩放+透明度变化）
  late AnimationController _breathController;
  
  /// 点击回弹动画控制器
  late AnimationController _bounceController;
  
  /// 水波纹动画控制器
  late AnimationController _rippleController;
  
  // ========== 动画曲线 ==========
  
  /// 呼吸缩放动画
  late Animation<double> _breathScale;
  
  /// 呼吸透明度动画
  late Animation<double> _breathOpacity;

  /// 呼吸阴影模糊半径动画
  late Animation<double> _breathBlur;
  
  /// 回弹缩放动画（使用弹簧物理曲线）
  late Animation<double> _bounceScale;
  
  /// 水波纹扩散动画
  late Animation<double> _rippleSize;
  
  /// 水波纹透明度动画
  late Animation<double> _rippleOpacity;
  
  /// 是否正在按下
  bool _isPressed = false;

  /// 获取当前主题色 (Normal vs Alert)
  bool get _isAlert => widget.countdownSeconds != null && widget.countdownSeconds! <= 0;
  
  // Emerald 500
  static const Color _emerald500 = Color(0xFF10B981);
  // Emerald 700
  static const Color _emerald700 = Color(0xFF047857);
  
  // Red 600
  static const Color _red600 = Color(0xFFDC2626);
  // Red 900
  static const Color _red900 = Color(0xFF7F1D1D);

  @override
  void initState() {
    super.initState();
    _initAnimations();
  }
  
  /// 初始化所有动画
  void _initAnimations() {
    // ---------- 呼吸动画（4秒周期，无限循环）----------
    _breathController = AnimationController(
      vsync: this,
      duration: const Duration(seconds: 4),
    );
    
    // 缩放：1.0 ↔ 1.05
    _breathScale = TweenSequence<double>([
      TweenSequenceItem(
        tween: Tween<double>(begin: 1.0, end: 1.05)
            .chain(CurveTween(curve: Curves.easeInOut)),
        weight: 50,
      ),
      TweenSequenceItem(
        tween: Tween<double>(begin: 1.05, end: 1.0)
            .chain(CurveTween(curve: Curves.easeInOut)),
        weight: 50,
      ),
    ]).animate(_breathController);
    
    // 透明度：1.0 ↔ 0.9 (用于背景)
    _breathOpacity = TweenSequence<double>([
      TweenSequenceItem(
        tween: Tween<double>(begin: 1.0, end: 0.9)
            .chain(CurveTween(curve: Curves.easeInOut)),
        weight: 50,
      ),
      TweenSequenceItem(
        tween: Tween<double>(begin: 0.9, end: 1.0)
            .chain(CurveTween(curve: Curves.easeInOut)),
        weight: 50,
      ),
    ]).animate(_breathController);

    // 阴影模糊：20 ↔ 40
    _breathBlur = TweenSequence<double>([
      TweenSequenceItem(
        tween: Tween<double>(begin: 20.0, end: 40.0)
            .chain(CurveTween(curve: Curves.easeInOut)),
        weight: 50,
      ),
      TweenSequenceItem(
        tween: Tween<double>(begin: 40.0, end: 20.0)
            .chain(CurveTween(curve: Curves.easeInOut)),
        weight: 50,
      ),
    ]).animate(_breathController);
    
    // 开始呼吸动画
    _breathController.repeat();
    
    // ---------- 回弹动画（弹簧效果）----------
    _bounceController = AnimationController(
      vsync: this,
      duration: const Duration(milliseconds: 600),
    );
    
    // 使用弹簧曲线模拟物理回弹
    // 按下时缩小到0.85，松开后弹回1.0并有过冲效果
    _bounceScale = TweenSequence<double>([
      TweenSequenceItem(
        tween: Tween<double>(begin: 1.0, end: 0.85)
            .chain(CurveTween(curve: Curves.easeOut)),
        weight: 20,
      ),
      TweenSequenceItem(
        tween: Tween<double>(begin: 0.85, end: 1.1) // 过冲
            .chain(CurveTween(curve: Curves.easeOut)),
        weight: 30,
      ),
      TweenSequenceItem(
        tween: Tween<double>(begin: 1.1, end: 0.98)
            .chain(CurveTween(curve: Curves.easeInOut)),
        weight: 25,
      ),
      TweenSequenceItem(
        tween: Tween<double>(begin: 0.98, end: 1.0)
            .chain(CurveTween(curve: Curves.easeInOut)),
        weight: 25,
      ),
    ]).animate(_bounceController);
    
    // ---------- 水波纹动画 ----------
    _rippleController = AnimationController(
      vsync: this,
      duration: const Duration(milliseconds: 600), // 匹配 React 600ms
    );
    
    // 水波纹从 0 放大到 4倍 (匹配 scale(4))
    _rippleSize = Tween<double>(begin: 0.0, end: 4.0).animate(
      CurvedAnimation(
        parent: _rippleController,
        curve: Curves.linear, // 匹配 ease-linear
      ),
    );
    
    // 水波纹透明度 0.5 -> 0
    _rippleOpacity = Tween<double>(begin: 0.5, end: 0.0).animate(
      CurvedAnimation(
        parent: _rippleController,
        curve: Curves.linear,
      ),
    );
  }

  @override
  void dispose() {
    _breathController.dispose();
    _bounceController.dispose();
    _rippleController.dispose();
    super.dispose();
  }
  
  /// 处理按下事件
  void _handleTapDown(TapDownDetails details) {
    setState(() => _isPressed = true);
    
    // 暂停呼吸动画 (可选，React版本没说暂停，但为了交互感保留)
    // _breathController.stop();
    
    // 播放按下反馈
    HapticFeedback.mediumImpact();
  }
  
  /// 处理松开事件
  void _handleTapUp(TapUpDetails details) {
    _triggerCheckIn();
  }
  
  /// 处理取消事件
  void _handleTapCancel() {
    setState(() => _isPressed = false);
    // _breathController.repeat();
  }
  
  /// 触发打卡
  void _triggerCheckIn() {
    setState(() => _isPressed = false);
    
    // 强烈触感反馈 - 极具解压感
    HapticFeedback.heavyImpact();
    
    // 播放回弹动画
    _bounceController.forward(from: 0);
    
    // 播放水波纹动画
    _rippleController.forward(from: 0);
    
    // 恢复呼吸动画
    /* Future.delayed(const Duration(milliseconds: 300), () {
      if (mounted) {
        _breathController.repeat();
      }
    }); */
    
    // 调用回调
    widget.onPressed?.call();
  }
  
  /// 格式化倒计时显示
  String _formatCountdown(int seconds) {
    final hours = (seconds ~/ 3600).toString().padLeft(2, '0');
    final minutes = ((seconds % 3600) ~/ 60).toString().padLeft(2, '0');
    final secs = (seconds % 60).toString().padLeft(2, '0');
    
    return '$hours:$minutes:$secs';
  }

  @override
  Widget build(BuildContext context) {
    final isAlert = _isAlert;
    final primaryColor = isAlert ? _red600 : _emerald500;
    final secondaryColor = isAlert ? _red900 : _emerald700;
    final shadowColor = isAlert 
        ? const Color.fromRGBO(220, 38, 38, 0.5) // red-600 with 0.5 opacity
        : const Color.fromRGBO(16, 185, 129, 0.4); // emerald-500 with 0.4 opacity

    return AnimatedBuilder(
      animation: Listenable.merge([
        _breathController,
        _bounceController,
        _rippleController,
      ]),
      builder: (context, child) {
        // 计算最终缩放值
        double scale = _breathScale.value;
        if (_bounceController.isAnimating) {
          scale = _bounceScale.value;
        } else if (_isPressed) {
          scale = 0.95; // 按下微缩
        }
        
        return SizedBox(
          width: widget.size * 1.5,
          height: widget.size * 1.5,
          child: Stack(
            alignment: Alignment.center,
            children: [
              // 外层模糊光晕 (Outer Glow)
              // 对应 <div className="absolute inset-0 rounded-full blur-xl opacity-50 bg-emerald-400"></div>
              Container(
                width: widget.size * 1.2,
                height: widget.size * 1.2,
                decoration: BoxDecoration(
                  shape: BoxShape.circle,
                  color: (isAlert ? Colors.red : const Color(0xFF34D399)).withOpacity(0.5), // emerald-400
                  boxShadow: [
                    BoxShadow(
                      color: (isAlert ? Colors.red : const Color(0xFF34D399)).withOpacity(0.5),
                      blurRadius: 60,
                      spreadRadius: 10,
                    )
                  ],
                ),
              ),

              // 主按钮
              Transform.scale(
                scale: scale,
                child: GestureDetector(
                  onTapDown: widget.isLoading ? null : _handleTapDown,
                  onTapUp: widget.isLoading ? null : _handleTapUp,
                  onTapCancel: _handleTapCancel,
                  child: Container(
                    width: widget.size,
                    height: widget.size,
                    clipBehavior: Clip.hardEdge, // overflow-hidden
                    decoration: BoxDecoration(
                      shape: BoxShape.circle,
                      // bg-gradient-to-br from-emerald-500 to-emerald-700
                      gradient: LinearGradient(
                        begin: Alignment.topLeft,
                        end: Alignment.bottomRight,
                        colors: [
                          primaryColor.withOpacity(_breathOpacity.value), // opacity change
                          secondaryColor.withOpacity(_breathOpacity.value),
                        ],
                      ),
                      // shadow-[0_0_50px_rgba(16,185,129,0.4)]
                      // 动态呼吸阴影
                      boxShadow: [
                        BoxShadow(
                          color: shadowColor.withOpacity(
                            // 基础 0.4/0.5, 呼吸时可能稍微增强, 这里简单跟随 _breathOpacity 微调或者直接用 _breathBlur
                            isAlert ? 0.5 : 0.4
                            // React keyframes: 0.4 -> 0.6
                            // 我们在这里动态计算:
                            // 0% -> 0.4
                            // 50% -> 0.6
                            // _breathBlur 是 20->40，可以映射一下
                            // (blur - 20) / 20 * 0.2 + 0.4
                          ), 
                          blurRadius: _breathBlur.value, // 20 -> 40
                          spreadRadius: 0,
                        ),
                      ],
                    ),
                    child: Stack(
                      alignment: Alignment.center,
                      children: [
                        // 水波纹效果层 (在按钮内部)
                        if (_rippleController.isAnimating)
                          Positioned.fill(
                            child: CustomPaint(
                              painter: RipplePainter(
                                progress: _rippleSize.value,
                                opacity: _rippleOpacity.value,
                                color: Colors.white.withOpacity(0.3), // bg-white/30
                              ),
                            ),
                          ),
                          
                        // 内容
                        Center(
                          child: widget.isLoading
                              ? const CircularProgressIndicator(
                                  color: Colors.white,
                                  strokeWidth: 2,
                                )
                              : Column(
                                  mainAxisSize: MainAxisSize.min,
                                  children: [
                                    // 顶部提示文字
                                    Text(
                                      isAlert ? '警告' : '确认平安',
                                      style: TextStyle(
                                        fontSize: widget.size * 0.1,
                                        color: Colors.white.withOpacity(0.9),
                                        fontWeight: FontWeight.w400,
                                      ),
                                    ),
                                    const SizedBox(height: 4),
                                    // 倒计时大数字
                                    if (widget.countdownSeconds != null)
                                      Text(
                                        _formatCountdown(widget.countdownSeconds!),
                                        style: TextStyle(
                                          fontSize: widget.size * 0.22,
                                          fontWeight: FontWeight.bold,
                                          color: Colors.white,
                                          fontFamily: 'monospace',
                                          letterSpacing: 1,
                                        ),
                                      ),
                                    const SizedBox(height: 8),
                                    // 底部提示文字
                                    Text(
                                      isAlert ? '立即报备' : '点击重置倒计时',
                                      style: TextStyle(
                                        fontSize: widget.size * 0.07,
                                        color: Colors.white.withOpacity(0.6),
                                      ),
                                    ),
                                  ],
                                ),
                        ),
                      ],
                    ),
                  ),
                ),
              ),
            ],
          ),
        );
      },
    );
  }
}

/// 水波纹绘制器
/// 
/// 使用 CustomPainter 绘制点击时的水波纹扩散效果
/// 实现平滑的从中心向外扩散并逐渐消失的动画
class RipplePainter extends CustomPainter {
  final double progress;  // 扩散进度 0.0 ~ 2.0
  final double opacity;   // 透明度 0.0 ~ 1.0
  final Color color;      // 水波纹颜色
  
  RipplePainter({
    required this.progress,
    required this.opacity,
    required this.color,
  });
  
  @override
  void paint(Canvas canvas, Size size) {
    final center = Offset(size.width / 2, size.height / 2);
    final maxRadius = size.width / 2;
    
    // 绘制多层水波纹
    for (int i = 0; i < 3; i++) {
      final delay = i * 0.15;
      final adjustedProgress = (progress - delay).clamp(0.0, 1.0);
      final adjustedOpacity = (opacity * (1 - adjustedProgress)).clamp(0.0, 1.0);
      
      if (adjustedOpacity > 0) {
        final paint = Paint()
          ..color = color.withOpacity(adjustedOpacity * 0.3)
          ..style = PaintingStyle.fill;
        
        canvas.drawCircle(
          center, 
          maxRadius * adjustedProgress, 
          paint,
        );
      }
    }
  }
  
  @override
  bool shouldRepaint(RipplePainter oldDelegate) {
    return oldDelegate.progress != progress || oldDelegate.opacity != opacity;
  }
}
