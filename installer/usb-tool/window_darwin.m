//go:build darwin && cgo

// The program's own window on macOS: an NSWindow with a WKWebView showing the tool's page, a menu bar (quit, edit)
// and a guard that keeps the window open while a format or write runs.
#import <Cocoa/Cocoa.h>
#import <WebKit/WebKit.h>

extern int goCanQuit(void);

@interface VNDelegate : NSObject <NSApplicationDelegate, NSWindowDelegate>
@property(strong) NSWindow *window;
@property BOOL quitting;
@end

@implementation VNDelegate
- (void)busy {
    NSAlert *a = [NSAlert new];
    a.messageText = @"작업 중입니다";
    a.informativeText = @"포맷이나 쓰기가 끝난 뒤에 닫으세요. 도중에 끝내면 USB가 망가질 수 있습니다.";
    [a beginSheetModalForWindow:self.window completionHandler:nil];
}
- (BOOL)applicationShouldTerminateAfterLastWindowClosed:(NSApplication *)app { return YES; }
- (NSApplicationTerminateReply)applicationShouldTerminate:(NSApplication *)app {
    if (self.quitting || goCanQuit()) return NSTerminateNow;
    [self busy];
    return NSTerminateCancel;
}
- (BOOL)windowShouldClose:(NSWindow *)w {
    if (goCanQuit()) return YES;
    [self busy];
    return NO;
}
@end

static VNDelegate *delegate;

static void addMenu(NSApplication *app) {
    NSMenu *bar = [NSMenu new];
    NSMenuItem *appItem = [NSMenuItem new];
    [bar addItem:appItem];
    NSMenu *appMenu = [NSMenu new];
    [appMenu addItemWithTitle:@"N 계기판 USB 가리기" action:@selector(hide:) keyEquivalent:@"h"];
    [appMenu addItem:[NSMenuItem separatorItem]];
    [appMenu addItemWithTitle:@"N 계기판 USB 종료" action:@selector(terminate:) keyEquivalent:@"q"];
    appItem.submenu = appMenu;
    NSMenuItem *editItem = [NSMenuItem new];
    [bar addItem:editItem];
    NSMenu *edit = [[NSMenu alloc] initWithTitle:@"편집"];
    [edit addItemWithTitle:@"실행 취소" action:@selector(undo:) keyEquivalent:@"z"];
    [edit addItem:[NSMenuItem separatorItem]];
    [edit addItemWithTitle:@"오려두기" action:@selector(cut:) keyEquivalent:@"x"];
    [edit addItemWithTitle:@"복사하기" action:@selector(copy:) keyEquivalent:@"c"];
    [edit addItemWithTitle:@"붙여넣기" action:@selector(paste:) keyEquivalent:@"v"];
    [edit addItemWithTitle:@"전체 선택" action:@selector(selectAll:) keyEquivalent:@"a"];
    editItem.submenu = edit;
    NSMenuItem *winItem = [NSMenuItem new];
    [bar addItem:winItem];
    NSMenu *win = [[NSMenu alloc] initWithTitle:@"윈도우"];
    [win addItemWithTitle:@"최소화" action:@selector(performMiniaturize:) keyEquivalent:@"m"];
    [win addItemWithTitle:@"닫기" action:@selector(performClose:) keyEquivalent:@"w"];
    winItem.submenu = win;
    app.mainMenu = bar;
}

void vnRunWindow(const char *url, const char *title) {
    @autoreleasepool {
        NSApplication *app = [NSApplication sharedApplication];
        [app setActivationPolicy:NSApplicationActivationPolicyRegular];
        delegate = [VNDelegate new];
        app.delegate = delegate;
        addMenu(app);
        NSRect frame = NSMakeRect(0, 0, 820, 760);
        NSWindow *w = [[NSWindow alloc] initWithContentRect:frame
                                                  styleMask:NSWindowStyleMaskTitled | NSWindowStyleMaskClosable |
                                                            NSWindowStyleMaskMiniaturizable | NSWindowStyleMaskResizable
                                                    backing:NSBackingStoreBuffered
                                                      defer:NO];
        w.title = [NSString stringWithUTF8String:title];
        w.minSize = NSMakeSize(520, 480);
        w.releasedWhenClosed = NO;
        w.delegate = delegate;
        delegate.window = w;
        WKWebViewConfiguration *cfg = [WKWebViewConfiguration new];
        cfg.websiteDataStore = [WKWebsiteDataStore nonPersistentDataStore];
        WKWebView *web = [[WKWebView alloc] initWithFrame:frame configuration:cfg];
        web.autoresizingMask = NSViewWidthSizable | NSViewHeightSizable;
        w.contentView = web;
        [web loadRequest:[NSURLRequest requestWithURL:[NSURL URLWithString:[NSString stringWithUTF8String:url]]]];
        [w center];
        [w makeKeyAndOrderFront:nil];
        [app activateIgnoringOtherApps:YES];
        [app run];
    }
}

void vnQuit(void) {
    dispatch_async(dispatch_get_main_queue(), ^{
        delegate.quitting = YES;
        [NSApp terminate:nil];
    });
}
