#include <jni.h>
#include <unistd.h>
#include <fcntl.h>
#include <signal.h>
#include <sys/ioctl.h>
#include <sys/types.h>
#include <termios.h>
#include <vector>
#include <string>
#include <cerrno>
#include <cstring>
#include <cstdio>
extern "C" JNIEXPORT jintArray JNICALL Java_id_universallinux_terminal_NativePty_spawn(JNIEnv*e,jobject,jobjectArray command,jobjectArray environment,jstring workingDir,jintArray dimensions){
 jsize ac=e->GetArrayLength(command),ec=e->GetArrayLength(environment);std::vector<std::string>a,v;
 for(int i=0;i<ac;i++){jstring s=(jstring)e->GetObjectArrayElement(command,i);const char*p=e->GetStringUTFChars(s,0);a.emplace_back(p);e->ReleaseStringUTFChars(s,p);e->DeleteLocalRef(s);}
 for(int i=0;i<ec;i++){jstring s=(jstring)e->GetObjectArrayElement(environment,i);const char*p=e->GetStringUTFChars(s,0);v.emplace_back(p);e->ReleaseStringUTFChars(s,p);e->DeleteLocalRef(s);}
 const char*cwd=e->GetStringUTFChars(workingDir,0);jint d[2]={24,80};e->GetIntArrayRegion(dimensions,0,2,d);
 std::vector<char*>av,ev;for(auto&x:a)av.push_back(const_cast<char*>(x.c_str()));av.push_back(nullptr);for(auto&x:v)ev.push_back(const_cast<char*>(x.c_str()));ev.push_back(nullptr);
 int master=posix_openpt(O_RDWR|O_NOCTTY|O_CLOEXEC);if(master<0){e->ReleaseStringUTFChars(workingDir,cwd);return nullptr;}
 if(grantpt(master)!=0||unlockpt(master)!=0){close(master);e->ReleaseStringUTFChars(workingDir,cwd);return nullptr;}
 char slaveName[256];if(ptsname_r(master,slaveName,sizeof(slaveName))!=0){close(master);e->ReleaseStringUTFChars(workingDir,cwd);return nullptr;}
 pid_t pid=fork();
 if(pid==0){close(master);setsid();int slave=open(slaveName,O_RDWR);if(slave<0)_exit(126);ioctl(slave,TIOCSCTTY,0);winsize ws{};ws.ws_row=d[0];ws.ws_col=d[1];ioctl(slave,TIOCSWINSZ,&ws);dup2(slave,0);dup2(slave,1);dup2(slave,2);if(slave>2)close(slave);if(chdir(cwd)!=0)chdir("/");execve(av[0],av.data(),ev.data());int err=errno;char msg[512];int len=snprintf(msg,sizeof(msg),"\r\n[PTY] execve PRoot gagal: errno=%d (%s), file=%s\r\n",err,strerror(err),av[0]);write(2,msg,len);_exit(err==ENOENT?127:126);}
 e->ReleaseStringUTFChars(workingDir,cwd);if(pid<0){close(master);return nullptr;}jint out[2]={master,(jint)pid};jintArray result=e->NewIntArray(2);e->SetIntArrayRegion(result,0,2,out);return result;
}
extern "C" JNIEXPORT jint JNICALL Java_id_universallinux_terminal_NativePty_read(JNIEnv*e,jobject,jint fd,jbyteArray b){jsize n=e->GetArrayLength(b);jbyte*p=e->GetByteArrayElements(b,0);ssize_t r=::read(fd,p,n);e->ReleaseByteArrayElements(b,p,0);if(r<0&&errno==EINTR)return 0;return (jint)r;}
extern "C" JNIEXPORT jint JNICALL Java_id_universallinux_terminal_NativePty_write(JNIEnv*e,jobject,jint fd,jbyteArray b,jint n){jbyte*p=e->GetByteArrayElements(b,0);ssize_t r=::write(fd,p,n);e->ReleaseByteArrayElements(b,p,JNI_ABORT);return (jint)r;}
extern "C" JNIEXPORT void JNICALL Java_id_universallinux_terminal_NativePty_resize(JNIEnv*,jobject,jint fd,jint rows,jint cols){winsize ws{};ws.ws_row=rows;ws.ws_col=cols;ioctl(fd,TIOCSWINSZ,&ws);}
extern "C" JNIEXPORT void JNICALL Java_id_universallinux_terminal_NativePty_closeSession(JNIEnv*,jobject,jint fd,jint pid){if(pid>0)kill(pid,SIGHUP);if(fd>=0)close(fd);}
