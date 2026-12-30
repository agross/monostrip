public class Probe {
 public static void main(String[] args) throws Exception {
   System.out.println("uid="+android.os.Process.myUid());
   Class<?> wm=Class.forName("android.view.OplusWindowManager");
   Object manager=wm.getMethod("getInstance").invoke(null);
   Class<?> listener=Class.forName("com.oplus.app.OplusSystemBarAttributesListener");
   Object l=listener.getConstructor().newInstance();
   try {
     boolean registered=(Boolean)wm.getMethod("registerSystemBarAttributesListener",listener).invoke(manager,l);
     System.out.println("registered="+registered);
     if(registered) wm.getMethod("unregisterSystemBarAttributesListener",listener).invoke(manager,l);
   }catch(java.lang.reflect.InvocationTargetException e){System.out.println(e.getCause());}
 }
}
