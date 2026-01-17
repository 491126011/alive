import 'package:flutter/material.dart';
import 'package:flutter/services.dart';
import 'pages/login_page.dart';

/// "活着么" (Still Here) Flutter 应用入口
/// 
/// 一款"死人开关"APP：
/// 用户必须在倒计时结束前点击按钮"打卡"续命
/// 若超时未打卡，系统自动通知其紧急联系人
void main() {
  WidgetsFlutterBinding.ensureInitialized();
  
  // 设置系统UI样式（状态栏透明）
  SystemChrome.setSystemUIOverlayStyle(
    const SystemUiOverlayStyle(
      statusBarColor: Colors.transparent,
      statusBarIconBrightness: Brightness.light,
      systemNavigationBarColor: Colors.black,
      systemNavigationBarIconBrightness: Brightness.light,
    ),
  );
  
  runApp(const StillHereApp());
}

/// 应用主题配置
/// 
/// 使用赛博朋克风格的深色主题，营造科技感和紧张感
class StillHereApp extends StatelessWidget {
  const StillHereApp({super.key});

  @override
  Widget build(BuildContext context) {
    return MaterialApp(
      title: '活着么',
      debugShowCheckedModeBanner: false,
      
      // 深色主题 - 赛博朋克风格
      theme: ThemeData(
        useMaterial3: true,
        brightness: Brightness.dark,
        
        // 主色调：霓虹青色
        colorScheme: ColorScheme.dark(
          primary: const Color(0xFF00F5FF),      // 霓虹青
          secondary: const Color(0xFFFF0080),    // 霓虹粉
          tertiary: const Color(0xFF7B68EE),     // 霓虹紫
          surface: const Color(0xFF0D0D0D),      // 深黑背景
          error: const Color(0xFFFF4757),        // 警告红
        ),
        
        // 背景色
        scaffoldBackgroundColor: const Color(0xFF0A0A0A),
        
        // 文字主题
        textTheme: const TextTheme(
          displayLarge: TextStyle(
            fontSize: 48,
            fontWeight: FontWeight.bold,
            letterSpacing: 2,
            color: Colors.white,
          ),
          titleLarge: TextStyle(
            fontSize: 24,
            fontWeight: FontWeight.w600,
            color: Colors.white,
          ),
          bodyLarge: TextStyle(
            fontSize: 16,
            color: Colors.white70,
          ),
        ),
      ),
      
      home: const LoginPage(),
    );
  }
}
