package id.universallinux.terminal
class NativePty {
 companion object { init { System.loadLibrary("universallinuxpty") } }
 external fun spawn(command:Array<String>,environment:Array<String>,workingDir:String,dimensions:IntArray):IntArray?
 external fun read(fd:Int,buffer:ByteArray):Int
 external fun write(fd:Int,buffer:ByteArray,length:Int):Int
 external fun resize(fd:Int,rows:Int,columns:Int)
 external fun closeSession(fd:Int,pid:Int)
}
