package com.akai;

import java.util.Map;

import com.bitwig.extension.api.Color;
import com.bitwig.extension.api.util.midi.ShortMidiMessage;
import com.bitwig.extension.callback.ShortMidiMessageReceivedCallback;
import com.bitwig.extension.controller.api.*;

import static com.akai.APC40LC3Extension.*;

public class LaunchControl3 {

  static final int NUM_ROWS = 3;

  static final int ROW_A_CC = 13;
  static final int ROW_B_CC = 21;

  static final int ROW_A_REL_CC = 77;
  static final int ROW_B_REL_CC = 85;

  static final int ROW_C_CC = 37;

  static final int MODE_MIXER = 1;
  static final int MODE_CONTROL = 2;

  static final int[] ROW_CCs = {
    ROW_A_CC,
    ROW_B_CC,
    ROW_C_CC
  };

  private final int[][] CONTROL_RAINBOW = {
    {255,   0,   0},
    {255,  60,   0},
    {255, 255,   0},
    {  0, 255,   0},
    {  0, 200, 100},
    {  0, 100, 255},
    {100,   0, 255},
    {255,   0, 100}
  };

  private Parameter[][] mMixerControls = {
    // first row (Send A)
    {
      mTrackBank.getItemAt(0).sendBank().getItemAt(0),
      mTrackBank.getItemAt(1).sendBank().getItemAt(0),
      mTrackBank.getItemAt(2).sendBank().getItemAt(0),
      mTrackBank.getItemAt(3).sendBank().getItemAt(0),
      mTrackBank.getItemAt(4).sendBank().getItemAt(0),
      mTrackBank.getItemAt(5).sendBank().getItemAt(0),
      mTrackBank.getItemAt(6).sendBank().getItemAt(0),
      mTrackBank.getItemAt(7).sendBank().getItemAt(0)
    },
    // second row (Send B)
    {
      mTrackBank.getItemAt(0).sendBank().getItemAt(1),
      mTrackBank.getItemAt(1).sendBank().getItemAt(1),
      mTrackBank.getItemAt(2).sendBank().getItemAt(1),
      mTrackBank.getItemAt(3).sendBank().getItemAt(1),
      mTrackBank.getItemAt(4).sendBank().getItemAt(1),
      mTrackBank.getItemAt(5).sendBank().getItemAt(1),
      mTrackBank.getItemAt(6).sendBank().getItemAt(1),
      mTrackBank.getItemAt(7).sendBank().getItemAt(1)
    },
  };

  private Parameter[][] mDeviceControls = {
    // first row
    {
      mEditorRemoteControls.getParameter(0),
      mEditorRemoteControls.getParameter(1),
      mEditorRemoteControls.getParameter(2),
      mEditorRemoteControls.getParameter(3),
      mMasterRemotes.getParameter(0),
      mMasterRemotes.getParameter(1),
      mMasterRemotes.getParameter(2),
      mMasterRemotes.getParameter(3),
    },
    // second row
    {
      mEditorRemoteControls.getParameter(4),
      mEditorRemoteControls.getParameter(5),
      mEditorRemoteControls.getParameter(6),
      mEditorRemoteControls.getParameter(7),
      mMasterRemotes.getParameter(4),
      mMasterRemotes.getParameter(5),
      mMasterRemotes.getParameter(6),
      mMasterRemotes.getParameter(7),
    },
  };

  private Map<Integer, Parameter[][]> mControls = Map.of(
    MODE_MIXER, mMixerControls,
    MODE_CONTROL, mDeviceControls
  );

  public static int mMode = MODE_MIXER;

  private MidiOut mMidiOut;
  private MidiIn mMidiIn;

  public void init() {
    mMidiIn = mControlMidiIn;
    mMidiOut = mControlMidiOut;
    mMidiIn.setMidiCallback((ShortMidiMessageReceivedCallback) msg -> onMidi(msg));
    
    mMidiOut.sendSysex("F0 00 20 29 02 16 02 7F F7"); // enable DAW mode

    // relative
    mMidiOut.sendMidi(0xB6, 0x45, 0x7F);
    mMidiOut.sendMidi(0xB6, 0x48, 0x7F);
    // mixer mode
    mMidiOut.sendMidi(0xB6, 0x1E, 0x01);

    // mMidiOut.sendMidi(0x9F, 0x0B, 0x7F); // enable feature control

    // mMidiOut.sendMidi(0xB7, 0x6F, 127); // brightness
    // mMidiOut.sendMidi(0xB7, 0x79, 0x0); // slow curve

    for (int i = 0; i < NUM_TRACKS; i++) {
      final int column = i;
      mTrackBank.getItemAt(column).color().addValueObserver((r, g, b) -> { updateColumnLED(column); });
      mControls.get(MODE_MIXER)[0][i].value().addValueObserver((val) -> { updateLED(0, column); });
      mControls.get(MODE_MIXER)[1][i].value().addValueObserver((val) -> { updateLED(1, column); });

      mControls.get(MODE_MIXER)[0][i].name().markInterested();
      mControls.get(MODE_MIXER)[1][i].name().markInterested();
      mControls.get(MODE_CONTROL)[0][i].name().markInterested();
      mControls.get(MODE_CONTROL)[0][i].name().markInterested();
    }
  }

  public void exit() {
    mMidiOut.sendSysex("F0 00 20 29 02 16 02 00 F7"); // disable DAW mode
  }

  private void updateAllLED()
  {
    for (int i = 0; i < NUM_TRACKS; i++)
      updateColumnLED(i);
  }

  private void updateColumnLED(int col) 
  {
    for (int i = 0; i < NUM_ROWS; i++)
      updateLED(i, col);
  }

  private String convertToHex(String string)
  {
    String converted = "";
    for (byte b : string.getBytes())
      converted += String.format("%02X ", b);
    return converted;
  }

  private void setText(int row, int col) 
  {
    String target = String.format("%02X", 13 + col + row * NUM_TRACKS);
    String config = String.format("%02X", 2);
    String channel = convertToHex("Channel " + col);
    String name = convertToHex(mControls.get(mMode)[row][col].name().get());

    int value = (int)(mControls.get(mMode)[row][col].get() * 127);
    String value_str = convertToHex(String.format("%d", value));

    mMidiOut.sendSysex("F0 00 20 29 02 16 04 " + target + " " + config + " F7");
    mMidiOut.sendSysex("F0 00 20 29 02 16 06 " + target + " 00 " + channel + "F7");
    mMidiOut.sendSysex("F0 00 20 29 02 16 06 " + target + " 01 " + name + "F7");
    mMidiOut.sendSysex("F0 00 20 29 02 16 06 " + target + " 02 " + value_str + "F7");
    mMidiOut.sendSysex("F0 00 20 29 02 16 04 " + target + " 7F F7");
  }

  private void updateLED(int row, int col) {
    if (mMode == MODE_MIXER)
    {
      Color color = mTrackBank.getItemAt(col).color().get();

      int r = color.getRed255();
      int g = color.getGreen255();
      int b = color.getBlue255();

      if (row == 0 || row == 1) {
        double value = mControls.get(MODE_MIXER)[row][col].get();
        setColour(row, col, (int)(r * value), (int)(g * value), (int)(b * value));
      }
      else {
        setColour(2, col, r, g, b);
      }
    }
    else if (mMode == MODE_CONTROL)
    {
      if (row < 2 && col < 4) {
        int idx = col + 4 * row;
        setColour(row, col, CONTROL_RAINBOW[idx][0], CONTROL_RAINBOW[idx][1], CONTROL_RAINBOW[idx][2]);
      }
      else {
        setColour(2, col, 0, 0, 0);
      }
    }
  }

  private void setColour(int row, int col, int r, int g, int b) {
    int index = ROW_CCs[row] + col;
    String idx = String.format("%02X", index);
    String rh = String.format("%02X", r/2);
    String gh = String.format("%02X", g/2);
    String bh = String.format("%02X", b/2);

    mMidiOut.sendSysex("F0 00 20 29 02 16 01 53 " + idx + " " + rh + " " + gh + " " + bh + " F7");
  }

  public class CCData {
    boolean isAnalog;
    boolean relative;
    int row;
    int col;

    public CCData(boolean a, boolean rel, int r, int c) {
      this.isAnalog = a;
      this.relative = rel;
      this.row = r;
      this.col = c;
    }
  }

  private CCData getCCData(int cc) {
    if (cc >= ROW_A_CC && cc <= ROW_A_CC + 7) return new CCData(true, false, 0, cc - ROW_A_CC);
    if (cc >= ROW_B_CC && cc <= ROW_B_CC + 7) return new CCData(true, false, 1, cc - ROW_B_CC);
    if (cc >= ROW_A_REL_CC && cc <= ROW_A_REL_CC + 7) return new CCData(true, true, 0, cc - ROW_A_REL_CC);
    if (cc >= ROW_B_REL_CC && cc <= ROW_B_REL_CC + 7) return new CCData(true, true, 1, cc - ROW_B_REL_CC);
    if (cc >= ROW_C_CC && cc <= ROW_C_CC + 7) return new CCData(false, false, 2, cc - ROW_C_CC);
    return new CCData(false, false, 0, 0);
  }

  private void processContinious(int row, int col, int value, boolean relative) {
    SettableRangedValue rangedValue = mControls.get(mMode)[row][col];

    if (relative)
    {
      if (value > 64) rangedValue.inc(0.03);
      else if (value < 64) rangedValue.inc(-0.03);
    }
    else
    {
      rangedValue.set(value, 128);
    }
    setText(row, col);
  }

  private void switchMode(int mode) {
    mHost.println("mode switch: " + mode);
    mMode = mode;

    updateKnobIndicators();

    // relative
    mMidiOut.sendMidi(0xB6, 0x45, 0x7F);
    mMidiOut.sendMidi(0xB6, 0x48, 0x7F);
    updateAllLED();
  }

  private void processCCButton(int row, int col, int value) {
    if (mMode == MODE_MIXER)
    {
      mControls.get(MODE_MIXER)[0][col].reset();
      mControls.get(MODE_MIXER)[1][col].reset();
      mRemoteControls[col].getParameter(0).reset();
    }
  }

  private void processCC(int channel, int cc, int value) {

    if (channel == 6 && cc == 30)
      switchMode(value);

    CCData data = getCCData(cc);
    if (data.isAnalog)
      processContinious(data.row, data.col, value, data.relative);
    else
      processCCButton(data.row, data.col, value);
  }

  private void onMidi(ShortMidiMessage msg) {
    final int code = msg.getStatusByte() & 0xF0;

    mHost.println("midi: " + msg.getStatusByte() + ", " + msg.getData1() + ", " + msg.getData2());

    switch (code) {
      // Note on/off
      case 0x80:
      case 0x90:
        break;
      // CC
      case 0xB0:
        processCC(msg.getStatusByte() & 0x0F, msg.getData1(), msg.getData2());
        break;
      default:
        mHost.println("Unhandled midi status: " + msg.getStatusByte());
        break;
    }
  }
}
