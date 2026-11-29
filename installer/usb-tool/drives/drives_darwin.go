package drives

import (
	"bufio"
	"bytes"
	"fmt"
	"os/exec"
	"strings"
)

func diskutil(args ...string) ([]byte, error) {
	var out, errb bytes.Buffer
	c := exec.Command("/usr/sbin/diskutil", args...)
	c.Stdout, c.Stderr = &out, &errb
	if err := c.Run(); err != nil {
		msg := strings.TrimSpace(errb.String() + " " + out.String())
		return out.Bytes(), fmt.Errorf("diskutil %s: %v %s", args[0], err, msg)
	}
	return out.Bytes(), nil
}

func info(id string) (map[string]any, error) {
	b, err := diskutil("info", "-plist", id)
	if err != nil {
		return nil, err
	}
	v, err := parsePlist(b)
	if err != nil {
		return nil, err
	}
	m, _ := v.(map[string]any)
	if m == nil {
		return nil, fmt.Errorf("diskutil info %s: no dictionary", id)
	}
	return m, nil
}

// List returns the USB sticks attached now.
func List() ([]Drive, error) {
	b, err := diskutil("list", "-plist", "external")
	if err != nil {
		return nil, err
	}
	v, err := parsePlist(b)
	if err != nil {
		return nil, err
	}
	top, _ := v.(map[string]any)
	var out []Drive
	for _, x := range pList(top, "AllDisksAndPartitions") {
		disk, _ := x.(map[string]any)
		id := pStr(disk, "DeviceIdentifier")
		if id == "" {
			continue
		}
		whole, err := info(id)
		if err != nil {
			continue
		}
		image := pStr(whole, "BusProtocol") == "Disk Image"
		usb := pStr(whole, "BusProtocol") == "USB" && !pBool(whole, "Internal") && pStr(whole, "VirtualOrPhysical") != "Virtual"
		if !usb && !(image && id == allowedImage()) {
			continue
		}
		d := Drive{ID: id, Model: strings.TrimSpace(pStr(whole, "MediaName")), Size: pInt(whole, "Size"), Image: image}
		switch pStr(disk, "Content") {
		case "FDisk_partition_scheme":
			d.Scheme = "MBR"
		case "GUID_partition_scheme":
			d.Scheme = "GPT"
		default:
			d.Scheme = "RAW"
		}
		parts := pList(disk, "Partitions")
		var vols []map[string]any
		for _, p := range parts {
			pm, _ := p.(map[string]any)
			c := pStr(pm, "Content")
			if c == "EFI" || c == "Apple_Boot" || c == "Microsoft Reserved" {
				continue
			}
			vols = append(vols, pm)
		}
		d.Partitions = len(vols)
		if len(parts) == 0 && pStr(disk, "MountPoint") != "" { // a volume on the whole disk, no partition table
			vols = []map[string]any{disk}
			d.Partitions = 1
		}
		for _, pm := range vols {
			vi, err := info(pStr(pm, "DeviceIdentifier"))
			if err != nil {
				continue
			}
			if d.Volume == "" || (d.Mount == "" && pStr(vi, "MountPoint") != "") {
				d.Volume = pStr(vi, "DeviceIdentifier")
				d.Mount = pStr(vi, "MountPoint")
				d.Name = pStr(vi, "VolumeName")
				d.FS = fsName(pStr(vi, "FilesystemUserVisibleName"))
				d.VolSize = pInt(vi, "Size")
				d.Free = pInt(vi, "FreeSpace")
				if d.Free == 0 {
					d.Free = pInt(vi, "APFSContainerFree")
				}
			}
		}
		out = append(out, d)
	}
	return out, nil
}

// format erases the whole stick: one MBR partition, FAT32, label VNUPDATE (newfs_msdos through diskutil; any size).
// diskutil's output lines are read as they come and reported as steps.
func format(d Drive, p Progress) error {
	c := exec.Command("/usr/sbin/diskutil", "eraseDisk", "FAT32", Label, "MBRFormat", "/dev/"+d.ID)
	var errb bytes.Buffer
	c.Stderr = &errb
	out, err := c.StdoutPipe()
	if err != nil {
		return err
	}
	if err := c.Start(); err != nil {
		return err
	}
	var all strings.Builder
	sc := bufio.NewScanner(out)
	for sc.Scan() {
		all.WriteString(sc.Text() + " ")
		formatLine(sc.Text(), p)
	}
	if err := c.Wait(); err != nil {
		return fmt.Errorf("diskutil eraseDisk: %v %s", err, strings.TrimSpace(errb.String()+" "+all.String()))
	}
	return nil
}

// Eject unmounts every volume of the stick and ejects it.
func Eject(d Drive) error {
	_, err := diskutil("eject", "/dev/"+d.ID)
	return err
}

// Verify runs the system's file system check on the volume (fsck_msdos through diskutil verifyVolume).
func Verify(d Drive) (string, error) {
	if d.Volume == "" {
		return "", fmt.Errorf("검사할 볼륨이 없습니다")
	}
	b, err := diskutil("verifyVolume", d.Volume)
	return strings.TrimSpace(string(b)), err
}
