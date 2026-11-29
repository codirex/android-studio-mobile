package org.codirex.asm.domain.javaassist;

import java.io.ByteArrayInputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** The parts of a class file that matter for overriding: names, flags, methods, generic signatures. Immutable. */
public final class ClassFile {

  public static final int ACC_PUBLIC = 0x0001;
  public static final int ACC_PRIVATE = 0x0002;
  public static final int ACC_PROTECTED = 0x0004;
  public static final int ACC_STATIC = 0x0008;
  public static final int ACC_FINAL = 0x0010;
  public static final int ACC_BRIDGE = 0x0040;
  public static final int ACC_INTERFACE = 0x0200;
  public static final int ACC_ABSTRACT = 0x0400;
  public static final int ACC_SYNTHETIC = 0x1000;

  /** One method of a class. */
  public static final class Method {
    private final int flags;
    private final String name;
    private final String descriptor;
    private final String signature;
    private final List<String> exceptions;

    Method(int flags, String name, String descriptor, String signature, List<String> exceptions) {
      this.flags = flags;
      this.name = name;
      this.descriptor = descriptor;
      this.signature = signature;
      this.exceptions = Collections.unmodifiableList(exceptions);
    }

    public int flags() {
      return flags;
    }

    public String name() {
      return name;
    }

    /** The erased type, for example {@code (Landroid/os/Bundle;)V}. */
    public String descriptor() {
      return descriptor;
    }

    /** The generic type, or null if the method has none. */
    public String signature() {
      return signature;
    }

    /** The internal names of the checked exceptions it declares. */
    public List<String> exceptions() {
      return exceptions;
    }

    public boolean is(int flag) {
      return (flags & flag) != 0;
    }
  }

  private final int flags;
  private final String name;
  private final String superName;
  private final List<String> interfaces;
  private final String signature;
  private final List<Method> methods;

  private ClassFile(
      int flags, String name, String superName, List<String> interfaces, String signature, List<Method> methods) {
    this.flags = flags;
    this.name = name;
    this.superName = superName;
    this.interfaces = Collections.unmodifiableList(interfaces);
    this.signature = signature;
    this.methods = Collections.unmodifiableList(methods);
  }

  public int flags() {
    return flags;
  }

  public boolean isInterface() {
    return (flags & ACC_INTERFACE) != 0;
  }

  public String name() {
    return name;
  }

  /** The internal name of the superclass; null for {@code java/lang/Object}. */
  public String superName() {
    return superName;
  }

  public List<String> interfaces() {
    return interfaces;
  }

  /** The generic signature of the class (its type parameters), or null. */
  public String signature() {
    return signature;
  }

  public List<Method> methods() {
    return methods;
  }

  /** Reads a class file. */
  public static ClassFile parse(byte[] data) throws IOException {
    DataInputStream in = new DataInputStream(new ByteArrayInputStream(data));
    if (in.readInt() != 0xCAFEBABE) {
      throw new IOException("not a class file");
    }
    in.readUnsignedShort();
    in.readUnsignedShort();
    int count = in.readUnsignedShort();
    String[] utf = new String[count];
    int[] classNames = new int[count];
    for (int i = 1; i < count; i++) {
      int tag = in.readUnsignedByte();
      switch (tag) {
        case 1:
          utf[i] = in.readUTF();
          break;
        case 3:
        case 4:
          in.readInt();
          break;
        case 5:
        case 6:
          in.readLong();
          i++;
          break;
        case 7:
          classNames[i] = in.readUnsignedShort();
          break;
        case 8:
        case 16:
        case 19:
        case 20:
          in.readUnsignedShort();
          break;
        case 9:
        case 10:
        case 11:
        case 12:
        case 17:
        case 18:
          in.readInt();
          break;
        case 15:
          in.readUnsignedByte();
          in.readUnsignedShort();
          break;
        default:
          throw new IOException("unknown constant " + tag);
      }
    }
    int flags = in.readUnsignedShort();
    String name = utf[classNames[in.readUnsignedShort()]];
    int superIndex = in.readUnsignedShort();
    String superName = superIndex == 0 ? null : utf[classNames[superIndex]];
    int interfaceCount = in.readUnsignedShort();
    List<String> interfaces = new ArrayList<>();
    for (int i = 0; i < interfaceCount; i++) {
      interfaces.add(utf[classNames[in.readUnsignedShort()]]);
    }
    int fields = in.readUnsignedShort();
    for (int i = 0; i < fields; i++) {
      in.readUnsignedShort();
      in.readUnsignedShort();
      in.readUnsignedShort();
      skipAttributes(in);
    }
    int methodCount = in.readUnsignedShort();
    List<Method> methods = new ArrayList<>();
    for (int i = 0; i < methodCount; i++) {
      int methodFlags = in.readUnsignedShort();
      String methodName = utf[in.readUnsignedShort()];
      String descriptor = utf[in.readUnsignedShort()];
      String signature = null;
      List<String> exceptions = new ArrayList<>();
      int attributes = in.readUnsignedShort();
      for (int a = 0; a < attributes; a++) {
        String attribute = utf[in.readUnsignedShort()];
        int length = in.readInt();
        if ("Signature".equals(attribute) && length == 2) {
          signature = utf[in.readUnsignedShort()];
        } else if ("Exceptions".equals(attribute)) {
          int n = in.readUnsignedShort();
          for (int e = 0; e < n; e++) {
            exceptions.add(utf[classNames[in.readUnsignedShort()]]);
          }
        } else {
          in.readFully(new byte[length]);
        }
      }
      methods.add(new Method(methodFlags, methodName, descriptor, signature, exceptions));
    }
    String classSignature = null;
    int attributes = in.readUnsignedShort();
    for (int a = 0; a < attributes; a++) {
      String attribute = utf[in.readUnsignedShort()];
      int length = in.readInt();
      if ("Signature".equals(attribute) && length == 2) {
        classSignature = utf[in.readUnsignedShort()];
      } else {
        in.readFully(new byte[length]);
      }
    }
    return new ClassFile(flags, name, superName, interfaces, classSignature, methods);
  }

  private static void skipAttributes(DataInputStream in) throws IOException {
    int attributes = in.readUnsignedShort();
    for (int a = 0; a < attributes; a++) {
      in.readUnsignedShort();
      in.readFully(new byte[in.readInt()]);
    }
  }
}
