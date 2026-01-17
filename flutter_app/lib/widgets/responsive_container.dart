import 'package:flutter/material.dart';
import 'package:flutter/foundation.dart' show kIsWeb;

/// 响应式容器包装器
/// 
/// 【设计目标】
/// 确保应用在不同平台和屏幕尺寸上都有良好的显示效果
/// 
/// 【多端适配策略】
/// 
/// 1. Mobile (iOS/Android/HarmonyOS)
///    - 全屏布局，充分利用屏幕空间
///    - 内容居中显示
///    - 底部留出安全区域（针对刘海屏和导航条）
/// 
/// 2. Web 端
///    - 限制最大宽度 600px，保持 App 般的精致感
///    - 居中显示，两侧可显示装饰背景
///    - 避免大屏幕上按钮变形或过大
/// 
/// 【鸿蒙适配说明】
/// 1. 使用 Platform.isAndroid 判断（HarmonyOS 运行 Flutter 时基于 Android 运行时）
/// 2. 某些 HarmonyOS 设备可能有不同的安全区域，建议使用 SafeArea
/// 3. 如果使用纯鸿蒙 ArkUI 开发，需要重新实现此逻辑
class ResponsiveContainer extends StatelessWidget {
  /// 子组件
  final Widget child;
  
  /// Web端最大宽度（默认600px，模拟手机屏幕）
  final double maxWebWidth;
  
  /// 是否显示Web端装饰背景
  final bool showWebBackground;
  
  /// 背景颜色（用于Web端两侧装饰）
  final Color? webBackgroundColor;
  
  const ResponsiveContainer({
    super.key,
    required this.child,
    this.maxWebWidth = 600,
    this.showWebBackground = true,
    this.webBackgroundColor,
  });

  @override
  Widget build(BuildContext context) {
    // 判断当前平台
    final bool isWebPlatform = kIsWeb;
    final screenWidth = MediaQuery.of(context).size.width;
    
    // Web端或宽屏设备使用限制宽度的布局
    if (isWebPlatform || _isWideScreen(context)) {
      return _buildWebLayout(context, screenWidth);
    }
    
    // Mobile端使用全屏布局
    return _buildMobileLayout(context);
  }
  
  /// 判断是否为宽屏设备（如平板横屏、桌面）
  bool _isWideScreen(BuildContext context) {
    final width = MediaQuery.of(context).size.width;
    // 宽度超过 768px 视为宽屏
    return width > 768;
  }
  
  /// 构建移动端布局（全屏）
  /// 
  /// 适用于：iOS、Android、HarmonyOS
  Widget _buildMobileLayout(BuildContext context) {
    return SafeArea(
      // 保留底部安全区域（针对底部导航条）
      bottom: true,
      // 保留顶部安全区域（针对刘海屏）
      top: true,
      child: child,
    );
  }
  
  /// 构建 Web 端布局（限制宽度 + 居中）
  /// 
  /// 特点：
  /// 1. 内容区限制最大宽度，保持 App 质感
  /// 2. 两侧显示装饰性背景
  /// 3. 添加微妙的阴影效果，模拟手机屏幕
  Widget _buildWebLayout(BuildContext context, double screenWidth) {
    final bgColor = webBackgroundColor ?? const Color(0xFF050505);
    
    return Container(
      // 整体背景（两侧可见）
      decoration: BoxDecoration(
        color: bgColor,
        // 添加微妙的纹理或渐变增强视觉层次
        gradient: showWebBackground
            ? LinearGradient(
                begin: Alignment.topLeft,
                end: Alignment.bottomRight,
                colors: [
                  bgColor,
                  const Color(0xFF0A0A0A),
                  bgColor,
                ],
              )
            : null,
      ),
      child: Center(
        child: Container(
          // 限制最大宽度
          constraints: BoxConstraints(maxWidth: maxWebWidth),
          // 添加阴影效果，模拟手机屏幕悬浮感
          decoration: BoxDecoration(
            color: Theme.of(context).scaffoldBackgroundColor,
            boxShadow: [
              BoxShadow(
                color: Colors.black.withOpacity(0.5),
                blurRadius: 30,
                spreadRadius: 5,
              ),
            ],
          ),
          child: SafeArea(
            bottom: true,
            top: true,
            child: child,
          ),
        ),
      ),
    );
  }
}

/// 响应式断点工具类
/// 
/// 提供常用的响应式判断方法
class ResponsiveBreakpoints {
  /// 小屏手机 (< 360px)
  static bool isSmallPhone(BuildContext context) =>
      MediaQuery.of(context).size.width < 360;
  
  /// 普通手机 (360px - 600px)
  static bool isPhone(BuildContext context) {
    final width = MediaQuery.of(context).size.width;
    return width >= 360 && width < 600;
  }
  
  /// 大屏手机/小平板 (600px - 768px)
  static bool isLargePhone(BuildContext context) {
    final width = MediaQuery.of(context).size.width;
    return width >= 600 && width < 768;
  }
  
  /// 平板 (768px - 1024px)
  static bool isTablet(BuildContext context) {
    final width = MediaQuery.of(context).size.width;
    return width >= 768 && width < 1024;
  }
  
  /// 桌面 (>= 1024px)
  static bool isDesktop(BuildContext context) =>
      MediaQuery.of(context).size.width >= 1024;
  
  /// 获取适合当前屏幕的按钮尺寸
  static double getButtonSize(BuildContext context) {
    final width = MediaQuery.of(context).size.width;
    
    if (width < 360) return 150;       // 小屏手机
    if (width < 600) return 180;       // 普通手机
    if (width < 768) return 200;       // 大屏手机
    return 220;                        // 平板及以上
  }
  
  /// 获取适合当前屏幕的字体缩放比例
  static double getFontScale(BuildContext context) {
    final width = MediaQuery.of(context).size.width;
    
    if (width < 360) return 0.85;
    if (width < 600) return 1.0;
    if (width < 768) return 1.1;
    return 1.2;
  }
}
